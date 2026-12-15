/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package controllers

import builders.{SessionBuilder, TitleBuilder}
import config.ApplicationConfig
import connectors.AgentClientMandateFrontendConnector
import controllers.auth.AuthAction
import forms.AtedForms.YesNoQuestion
import org.jsoup.Jsoup
import org.mockito.ArgumentMatchers
import org.mockito.Mockito.*
import org.scalatest.BeforeAndAfterEach
import org.scalatestplus.mockito.MockitoSugar
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import play.api.i18n.{Lang, MessagesApi, MessagesImpl}
import play.api.mvc.{AnyContentAsFormUrlEncoded, MessagesControllerComponents, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.*
import testhelpers.MockAuthUtil
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.http.HeaderCarrier
import utils.AtedConstants
import views.html.{BtaNavigationLinks, confirmPastReturn}

import scala.concurrent.Future

class ExistingReturnQuestionControllerSpec extends PlaySpec with GuiceOneServerPerSuite with MockitoSugar with BeforeAndAfterEach with MockAuthUtil {

  val messagesApi: MessagesApi                                          = app.injector.instanceOf[MessagesApi]
  given messages: MessagesImpl                              = MessagesImpl(Lang("en-GB"), messagesApi)
  val btaNavigationLinksView: BtaNavigationLinks                        = app.injector.instanceOf[BtaNavigationLinks]
  val mockServiceInfoService: ServiceInfoService                        = mock[ServiceInfoService]
  given hc: HeaderCarrier                                   = HeaderCarrier()
  given mockAppConfig: ApplicationConfig                         = app.injector.instanceOf[ApplicationConfig]
  val mockMcc: MessagesControllerComponents                             = app.injector.instanceOf[MessagesControllerComponents]
  val template: confirmPastReturn                                       = app.injector.instanceOf[views.html.confirmPastReturn]
  val mockDataCacheService: DataCacheService                            = mock[DataCacheService]
  val mockSummaryReturnsService: SummaryReturnsService                  = mock[SummaryReturnsService]
  val mockSubscriptionDataService: SubscriptionDataService              = mock[SubscriptionDataService]
  val mockMandateFrontendConnector: AgentClientMandateFrontendConnector = mock[AgentClientMandateFrontendConnector]
  val mockDetailsService: DetailsService                                = mock[DetailsService]
  val mockPropertyDetailsService: PropertyDetailsService                = mock[PropertyDetailsService]
  val mockReliefsService: ReliefsService                                = mock[ReliefsService]
  val mockBackLinkCacheService: BackLinkCacheService                    = mock[BackLinkCacheService]
  val confirmAddressUrl: String = "http://localhost:9916/ated/liability/confirm-address/view/2017/123456789026?mode=editSubmitted"

  val periodKey: Int           = 2015
  val returnTypeCharge: String = "CR"
  val returnTypeRelief: String = "RR"

  class Setup {

    val mockAuthAction: AuthAction = new AuthAction(
      mockAppConfig,
      mockDelegationService,
      mockAuthConnector
    )

    val testExistingReturnQuestionController: ExistingReturnQuestionController = new ExistingReturnQuestionController(
      mockMcc,
      mockAuthAction,
      mockServiceInfoService,
      mockDataCacheService,
      template
    )
    val userId = "user-7c6d5c8d-3f4f-4c2a-9f3f-0d7d8a1e2b9c"

    def getWithAuthorisedUser(test: Future[Result] => Any): Unit = {
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(mockServiceInfoService.getPartial(using ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(btaNavigationLinksView()(messages, mockAppConfig)))

      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.any())(using ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some("XN1200000100001")))

      when(
        mockDataCacheService.fetchAndGetData[YesNoQuestion](
          ArgumentMatchers.eq(AtedConstants.ExistingReturnQuestionFormId)
        )(using ArgumentMatchers.any(), ArgumentMatchers.any())
      ).thenReturn(
        Future.successful(None)
      )

      when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
      val result = testExistingReturnQuestionController.view(periodKey, returnTypeCharge).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def getWithAuthorisedUserWithSomeData(test: Future[Result] => Any, fromConfirmAddress: Boolean = false): Unit = {
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)

      when(mockServiceInfoService.getPartial(using ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(btaNavigationLinksView()(messages, mockAppConfig)))

      when(
        mockDataCacheService
          .fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))(using ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some("XN1200000100001")))

      when(
        mockDataCacheService.fetchAndGetData[YesNoQuestion](
          ArgumentMatchers.eq(AtedConstants.ExistingReturnQuestionFormId)
        )(using ArgumentMatchers.any(), ArgumentMatchers.any())
      ).thenReturn(
        Future.successful(None)
      )

      val fakeRequest = if (fromConfirmAddress) {
        SessionBuilder.buildRequestWithSession(userId).withHeaders("referer" -> confirmAddressUrl)
      } else {
        SessionBuilder.buildRequestWithSession(userId)
      }

      val result = testExistingReturnQuestionController
        .view(periodKey, returnTypeRelief)
        .apply(fakeRequest)
      test(result)
    }

    def getWithUnAuthorisedUser(test: Future[Result] => Any): Unit = {
      val authMock = authResultDefault(AffinityGroup.Organisation, invalidEnrolmentSet)
      setInvalidAuthMocks(authMock)
      val result = testExistingReturnQuestionController.view(periodKey, returnTypeCharge).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def submitWithAuthorisedFormUser(fakeRequest: FakeRequest[AnyContentAsFormUrlEncoded])(test: Future[Result] => Any): Unit = {
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(
        mockDataCacheService
          .fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))(using ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockBackLinkCacheService.clearBackLinks(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(Nil))
      when(mockBackLinkCacheService.saveBackLink(ArgumentMatchers.any(), ArgumentMatchers.any())(using ArgumentMatchers.any()))
        .thenReturn(Future.successful(None))

      when(
        mockDataCacheService.saveFormData[YesNoQuestion](
          ArgumentMatchers.eq(AtedConstants.ExistingReturnQuestionFormId),
          ArgumentMatchers.any[YesNoQuestion]()
        )(using ArgumentMatchers.any(), ArgumentMatchers.any())
      ).thenReturn(
        Future.successful(YesNoQuestion(Some(true)))
      )
      val result = testExistingReturnQuestionController
        .submit(periodKey, returnTypeCharge)
        .apply(SessionBuilder.updateRequestFormWithSession(fakeRequest, userId))
      test(result)
    }
  }

  override def beforeEach(): Unit = {}

  "ReturnTypeController" must {
    "returnType" must {

      "unauthorised users" must {
        "respond with a redirect" in new Setup {
          getWithUnAuthorisedUser { result =>
            status(result) must be(SEE_OTHER)
          }
        }

        "be redirected to the unauthorised page" in new Setup {
          getWithUnAuthorisedUser { result =>
            redirectLocation(result).get must include("/ated/unauthorised")
          }

        }
      }

      "Authorised users" must {
        "show the return type view in version 2" in new Setup {
          getWithAuthorisedUser { result =>
            status(result) must be(OK)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildTitle("Did you file a return for this property in 2014 to 2015?"))
            assert(document.getElementById("service-info-list").text() === "Home Manage account Messages Help and contact")
            document
              .getElementsByTag("h1")
              .text() must include("Did you file a return for this property in 2014 to 2015?")
          }
        }
        "show the return type view with saved data" in new Setup {
          getWithAuthorisedUserWithSomeData { result =>
            status(result) must be(OK)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildTitle("Did you file a return for this property in 2014 to 2015?"))
            document
              .getElementsByTag("h1")
              .text() must include("Did you file a return for this property in 2014 to 2015?")
          }
        }
        "have a back link which goes to the address confirmation" when {
          "the user came from the address confirmation when editing an existing return" in new Setup {
            getWithAuthorisedUserWithSomeData(
              result => {
                status(result) must be(OK)
                val document = Jsoup.parse(contentAsString(result))
                document.getElementsByClass("govuk-back-link").attr("href") must be(
                  "/ated/liability/confirm-address/view/2017/123456789026?mode=editSubmitted")
              },
              fromConfirmAddress = true
            )
          }
        }
      }
    }

    "submit" must {
      "for authorised user" must {
        "with valid form data" must {
          "with invalid form, return BadRequest" in new Setup {
            when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
            submitWithAuthorisedFormUser(FakeRequest()
              .withMethod("POST")
              .withFormUrlEncodedBody(
                "yesNo" -> "")
            ) { result =>
              status(result) must be(BAD_REQUEST)
              val doc = Jsoup.parse(contentAsString(result))
              doc.getElementsByClass("govuk-error-summary__list").html() must include("Select yes if you filed a return for this property last year")
            }
          }

          "with returnType=CR - chargeable return, status is OK" in new Setup {
            submitWithAuthorisedFormUser(FakeRequest()
              .withMethod("POST")
              .withFormUrlEncodedBody(
                "yesNo" -> "true")
            ) { result =>
              status(result) must be(SEE_OTHER)
              redirectLocation(result).get must be("/ated/existing-return/select/2015/CR")
            }
          }

          "with returnType=anything else, status is Redirect" in new Setup {
            submitWithAuthorisedFormUser(FakeRequest()
              .withMethod("POST")
              .withFormUrlEncodedBody(
                "yesNo" -> "false")
            ) { result =>
              status(result) must be(SEE_OTHER)
              redirectLocation(result).get must be("/ated/liability/address-lookup/view/2015")
            }
          }
        }
      }
    }
  }

}
