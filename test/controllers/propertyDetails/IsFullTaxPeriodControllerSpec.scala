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

package controllers.propertyDetails

import java.util.UUID
import builders.{PropertyDetailsBuilder, SessionBuilder, TitleBuilder}
import config.ApplicationConfig
import controllers.auth.AuthAction
import models.*

import java.time.LocalDate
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
import services.{BackLinkCacheService, DataCacheService, PropertyDetailsCacheSuccessResponse, PropertyDetailsService, ServiceInfoService}
import testhelpers.MockAuthUtil
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.http.HeaderCarrier
import utils.AtedConstants
import utils.AtedConstants.editFromSummaryControllerId
import utils.AtedUtils.EDIT_FROM_SUMMARY
import views.html.BtaNavigationLinks

import scala.concurrent.Future

class IsFullTaxPeriodControllerSpec extends PlaySpec with GuiceOneServerPerSuite
  with MockitoSugar with BeforeAndAfterEach with MockAuthUtil {

  given mockAppConfig: ApplicationConfig = app.injector.instanceOf[ApplicationConfig]
  given hc: HeaderCarrier = HeaderCarrier()

  val mockMcc: MessagesControllerComponents = app.injector.instanceOf[MessagesControllerComponents]
  val mockPropertyDetailsService: PropertyDetailsService = mock[PropertyDetailsService]
  val mockDataCacheService: DataCacheService = mock[DataCacheService]
  val mockBackLinkCacheService: BackLinkCacheService = mock[BackLinkCacheService]
  val mockPropertyDetailsInReliefController: PropertyDetailsInReliefController = mock[PropertyDetailsInReliefController]
  val mockPropertyDetailsTaxAvoidanceController: PropertyDetailsTaxAvoidanceSchemeController = mock[PropertyDetailsTaxAvoidanceSchemeController]
  val mockPropertyDetailsSummaryController: PropertyDetailsSummaryController = mock[PropertyDetailsSummaryController]
  val messagesApi: MessagesApi = app.injector.instanceOf[MessagesApi]
  given messages: MessagesImpl = MessagesImpl(Lang("en-GB"), messagesApi)
  val btaNavigationLinksView: BtaNavigationLinks = app.injector.instanceOf[BtaNavigationLinks]
  val mockServiceInfoService: ServiceInfoService = mock[ServiceInfoService]
  val injectedViewInstance = app.injector.instanceOf[views.html.propertyDetails.isFullTaxPeriod]

  val periodKey: Int = 2015

  class Setup {

    val mockAuthAction: AuthAction = new AuthAction(
      mockAppConfig,
      mockDelegationService,
      mockAuthConnector
    )

    val testIsFullTaxPeriodController: IsFullTaxPeriodController = new IsFullTaxPeriodController(
      mockMcc,
      mockAuthAction,
      mockPropertyDetailsInReliefController,
      mockPropertyDetailsTaxAvoidanceController,
      mockPropertyDetailsSummaryController,
      mockServiceInfoService,
      mockPropertyDetailsService,
      mockDataCacheService,
      mockBackLinkCacheService,
      injectedViewInstance
    )

    def getWithUnAuthorisedUser(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, invalidEnrolmentSet)
      setInvalidAuthMocks(authMock)
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      val result = testIsFullTaxPeriodController.view("1", None).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def getDataWithAuthorisedUser(propertyDetails: PropertyDetails)(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(mockServiceInfoService.getPartial(using ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(btaNavigationLinksView()(messages, mockAppConfig)))
      when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
      when(mockBackLinkCacheService.saveBackLink(ArgumentMatchers.any(), ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))


      when(mockDataCacheService.fetchAndGetData[Boolean](ArgumentMatchers.any())
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(None))
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockPropertyDetailsService.retrieveDraftPropertyDetails(ArgumentMatchers.any())(using ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(PropertyDetailsCacheSuccessResponse(propertyDetails)))
      val result = testIsFullTaxPeriodController.view(propertyDetails.id, None).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def getFormBundleDatWithAuthorisedUser(propertyDetails: PropertyDetails)(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
      when(mockDataCacheService.fetchAndGetData[Boolean](ArgumentMatchers.any())
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some(true)))
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockPropertyDetailsService.retrieveDraftPropertyDetails(ArgumentMatchers.any())(using ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(PropertyDetailsCacheSuccessResponse(propertyDetails)))
      val result = testIsFullTaxPeriodController.view(propertyDetails.id, None).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def editFromSummary(propertyDetails: PropertyDetails)(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockPropertyDetailsService.retrieveDraftPropertyDetails(ArgumentMatchers.any())(using ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(PropertyDetailsCacheSuccessResponse(propertyDetails)))
      when(
        mockDataCacheService.saveFormData[String](
          ArgumentMatchers.any(),
          ArgumentMatchers.any()
        )(using ArgumentMatchers.any(), ArgumentMatchers.any())
      ).thenReturn(Future.successful(testIsFullTaxPeriodController.controllerId))

      val result = testIsFullTaxPeriodController.editFromSummary(propertyDetails.id).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def saveWithUnAuthorisedUser(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, invalidEnrolmentSet)
      setInvalidAuthMocks(authMock)
      val result = testIsFullTaxPeriodController.save("1", periodKey, None).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def submitWithAuthorisedUser(fakeRequest: FakeRequest[AnyContentAsFormUrlEncoded], mode: Option[String] = None)(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockPropertyDetailsService.saveDraftIsFullTaxPeriod(
        ArgumentMatchers.eq("1"), ArgumentMatchers.any())(using ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(OK))

      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      val result = testIsFullTaxPeriodController.save("1", periodKey, mode)
        .apply(SessionBuilder.updateRequestFormWithSession(fakeRequest, userId))

      test(result)
    }
  }

  "IsFullTaxPeriodController" must {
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

      "show the chargeable property details value view with no data" in new Setup {
        val propertyDetails: PropertyDetails = PropertyDetailsBuilder.getPropertyDetails("1", Some("postCode")).copy(period = None)

        getDataWithAuthorisedUser(propertyDetails) {
          result =>
            status(result) must be(OK)
        }
      }

      "show the chargeable property details value view with data when propertyDetails has a formBundleReturn" in new Setup {
        val propertyDetails: PropertyDetails = PropertyDetailsBuilder.getPropertyDetailsWithFormBundleReturn("1", Some("postCode"))

        getDataWithAuthorisedUser(propertyDetails) {
          result =>
            status(result) must be(OK)
        }
      }

      "show the chargeable property details value view with data" in new Setup {
        val propertyDetails: PropertyDetails = PropertyDetailsBuilder.getPropertyDetails("1", Some("postCode")).copy(period = None)

        getFormBundleDatWithAuthorisedUser(propertyDetails) {
          result =>
            status(result) must be(OK)
        }
      }

      "show the chargeable property details value view with existing data" in new Setup {
        val propertyDetailsPeriod: Option[PropertyDetailsPeriod] = PropertyDetailsBuilder
          .getPropertyDetailsPeriodDatesLiable(LocalDate.parse("1970-12-01"), LocalDate.parse("1999-03-02"))
          .map(_.copy(isFullPeriod = Some(false)))
        val propertyDetails: PropertyDetails = PropertyDetailsBuilder.getPropertyDetails("1", Some("postCode")).copy(period = propertyDetailsPeriod)
        getDataWithAuthorisedUser(propertyDetails) {
          result =>
            status(result) must be(OK)
            val document = Jsoup.parse(contentAsString(result))
            document.getElementById("isFullPeriod").attr("value") must be("true")
            document.getElementById("isFullPeriod-2").attr("value") must be("false")
            assert(document.getElementById("service-info-list").text() === "Home Manage account Messages Help and contact")
        }
      }
    }
  }

  "editFromSummary" must {

    "Authorised users" must {

      "save the entry controller when edit from summary is called" in new Setup {
        val propertyDetails: PropertyDetails = PropertyDetailsBuilder.getPropertyDetails("1", Some("postCode"))
        editFromSummary(propertyDetails) { result =>
          status(result) must be(OK)

          verify(mockDataCacheService).saveFormData[String](
            ArgumentMatchers.eq(editFromSummaryControllerId),
            ArgumentMatchers.eq(testIsFullTaxPeriodController.controllerId)
          )(using ArgumentMatchers.any(), ArgumentMatchers.any())
        }
      }

      "show the chargeable property details value view with no data and set the back link to the summary page" in new Setup {
        val propertyDetails: PropertyDetails = PropertyDetailsBuilder.getPropertyDetails("1", Some("postCode"))

        editFromSummary(propertyDetails) {
          result =>
            status(result) must be(OK)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildTitle("Is the ATED charge for the full chargeable period?"))

            document.getElementsByClass("govuk-back-link").text must be("Back")
            document.getElementsByClass("govuk-back-link").attr("href") must include("/ated/liability/create/summary")
        }
      }
    }
  }
  "save" must {
    "unauthorised users" must {

      "be redirected to the login page" in new Setup {
        saveWithUnAuthorisedUser { result =>
          status(result) must be(SEE_OTHER)
          redirectLocation(result).get must include("/ated/unauthorised")
        }
      }
    }

    "Authorised users" must {
      "retrieve the entry controller when showing the chargeable property details view" in new Setup {
        val propertyDetails: PropertyDetails = PropertyDetailsBuilder.getPropertyDetails("1", Some("postCode"))

        getDataWithAuthorisedUser(propertyDetails) { result =>
          status(result) must be(OK)

          verify(mockDataCacheService, atLeastOnce())
            .fetchAndGetData[String](
              ArgumentMatchers.eq(editFromSummaryControllerId)
            )(using ArgumentMatchers.any(), ArgumentMatchers.any())
        }
      }
      "for invalid data, return BAD_REQUEST" in new Setup {
        when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
        submitWithAuthorisedUser(FakeRequest()
          .withMethod("POST")
          .withFormUrlEncodedBody(
            "isFullPeriod" -> "2")
        ) { result =>
            status(result) must be(BAD_REQUEST)
        }
      }
      "for valid data set to false forward to the In Relief Page" in new Setup {
        when(mockBackLinkCacheService.saveBackLink(ArgumentMatchers.any(), ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
        submitWithAuthorisedUser(FakeRequest()
          .withMethod("POST")
          .withFormUrlEncodedBody(
            "isFullPeriod" -> "false")
        ) { result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/liability/create/in-relief/view")
        }
      }
      "for valid data set to true forward to the TaxAvoidance Page" in new Setup {
        when(mockBackLinkCacheService.saveBackLink(ArgumentMatchers.any(), ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
        submitWithAuthorisedUser(FakeRequest()
          .withMethod("POST")
          .withFormUrlEncodedBody(
            "isFullPeriod" -> "true")
        ) { result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/liability/create/tax-avoidance/view")
        }
      }
      "for valid data when editing from summary (Mode = EDIT_FROM_SUMMARY), redirect to the summary page" in new Setup {
        when(mockBackLinkCacheService.saveBackLink(ArgumentMatchers.any(), ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
        submitWithAuthorisedUser(FakeRequest()
          .withMethod("POST")
          .withFormUrlEncodedBody(
            "isFullPeriod" -> "true"),
          Some(EDIT_FROM_SUMMARY)
        ) { result =>
          status(result) must be(SEE_OTHER)
          redirectLocation(result).get must include("/ated/liability/create/summary/1")
        }
      }
    }
  }
}

