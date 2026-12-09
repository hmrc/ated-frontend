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

import builders.*
import config.ApplicationConfig
import controllers.auth.AuthAction
import models.*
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
import services.{AddressLookupService, BackLinkCacheService, DataCacheService, PropertyDetailsService, ServiceInfoService}
import testhelpers.MockAuthUtil
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.audit.DefaultAuditConnector
import utils.AtedConstants
import views.html.BtaNavigationLinks
import views.html.propertyDetails.{addressLookup, addressLookupResults}

import scala.concurrent.Future

class AddressLookupControllerSpec extends PlaySpec with GuiceOneServerPerSuite with MockitoSugar with BeforeAndAfterEach with MockAuthUtil {

  given mockAppConfig: ApplicationConfig = app.injector.instanceOf[ApplicationConfig]

  given hc: HeaderCarrier = HeaderCarrier()

  val mockMcc: MessagesControllerComponents = app.injector.instanceOf[MessagesControllerComponents]
  val mockAuditConnector: DefaultAuditConnector = mock[DefaultAuditConnector]
  val mockAddressLookupService: AddressLookupService = mock[AddressLookupService]
  val mockBackLinkCacheService: BackLinkCacheService = mock[BackLinkCacheService]
  val mockPropertyDetailsService: PropertyDetailsService = mock[PropertyDetailsService]
  val mockDataCacheService: DataCacheService = mock[DataCacheService]
  val mockConfirmAddressController: ConfirmAddressController = mock[ConfirmAddressController]
  val messagesApi: MessagesApi = app.injector.instanceOf[MessagesApi]

  given messages: MessagesImpl = MessagesImpl(Lang("en-GB"), messagesApi)

  val btaNavigationLinksView: BtaNavigationLinks = app.injector.instanceOf[BtaNavigationLinks]
  val mockServiceInfoService: ServiceInfoService = mock[ServiceInfoService]
  val injectedViewInstance: addressLookup = app.injector.instanceOf[views.html.propertyDetails.addressLookup]
  val injectedViewInstanceResults: addressLookupResults = app.injector.instanceOf[views.html.propertyDetails.addressLookupResults]

  val periodKey: Int = 2015

  val address1: AddressLookupRecord = AddressLookupRecord(
    1, AddressSearchResult(List("1", "result street"), None, None, "XX1 1XX", AddressLookupCountry("UK", "UK")))
  val address2: AddressLookupRecord = AddressLookupRecord(
    2, AddressSearchResult(List("2", "result street"), None, None, "XX1 1XX", AddressLookupCountry("UK", "UK")))
  val address3: AddressLookupRecord = AddressLookupRecord(
    3, AddressSearchResult(List("3", "result street"), None, None, "XX1 1XX", AddressLookupCountry("UK", "UK")))

  class Setup {

    val mockAuthAction: AuthAction = new AuthAction(
      mockAppConfig,
      mockDelegationService,
      mockAuthConnector
    )

    val testAddressLookupController: AddressLookupController = new AddressLookupController(
      mockMcc,
      mockAuditConnector,
      mockAddressLookupService,
      mockAuthAction,
      mockServiceInfoService,
      mockBackLinkCacheService,
      mockPropertyDetailsService,
      mockDataCacheService,
      injectedViewInstance,
      injectedViewInstanceResults
    )

    def viewWithUnAuthorisedUser(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, invalidEnrolmentSet)
      setInvalidAuthMocks(authMock)
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
      val result = testAddressLookupController.view(None, periodKey).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def viewWithAuthorisedUser(id: Option[String])(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(mockServiceInfoService.getPartial(using ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(btaNavigationLinksView()(messages, mockAppConfig)))
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
      val result = testAddressLookupController.view(id, periodKey).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def findWithUnAuthorisedUser(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, invalidEnrolmentSet)
      setInvalidAuthMocks(authMock)
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      val result = testAddressLookupController.find(None, periodKey).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def findWithAuthorisedUser(id: Option[String], fakeRequest: FakeRequest[AnyContentAsFormUrlEncoded],
                                 results: AddressSearchResults)(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockAddressLookupService.find(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(results))
      val result = testAddressLookupController.find(id, periodKey).apply(SessionBuilder.updateRequestFormWithSession(fakeRequest, userId))
      test(result)
    }

    def saveWithUnAuthorisedUser(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, invalidEnrolmentSet)
      setInvalidAuthMocks(authMock)
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      val result = testAddressLookupController.save(None, periodKey).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }

    def saveWithAuthorisedUser(id: Option[String],
                             periodKey: Int, fakeRequest: FakeRequest[AnyContentAsFormUrlEncoded],
                             results: Option[AddressSearchResults],
                             selected: Option[PropertyDetailsAddress])(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockAddressLookupService.retrieveCachedSearchResults()(using ArgumentMatchers.any())).thenReturn(Future.successful(results))
      when(mockAddressLookupService.findById(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(selected))

      val result = testAddressLookupController.save(id, periodKey).apply(SessionBuilder.updateRequestFormWithSession(fakeRequest, userId))
      test(result)
   }

    def manualAddressRedirect(id: Option[String])(test: Future[Result] => Any): Unit = {
      val userId = s"user-${UUID.randomUUID}"
      val authMock = authResultDefault(AffinityGroup.Organisation, defaultEnrolmentSet)
      setAuthMocks(authMock)
      when(mockDataCacheService.fetchAndGetData[String](ArgumentMatchers.eq(AtedConstants.DelegatedClientAtedRefNumber))
        (using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("XN1200000100001")))
      when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(Some("http://")))
      when(mockBackLinkCacheService.saveBackLink(ArgumentMatchers.any(), ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
      val result = testAddressLookupController.manualAddressRedirect(id, periodKey, None).apply(SessionBuilder.buildRequestWithSession(userId))
      test(result)
    }
  }

  override def beforeEach(): Unit = {

    reset(mockAuditConnector)
    reset(mockAddressLookupService)
    reset(mockBackLinkCacheService)
    reset(mockPropertyDetailsService)
    reset(mockDelegationService)
    reset(mockDataCacheService)
  }

  "AddressLookupController" must {
    "view" must {

      "unauthorised users" must {

        "respond with a redirect" in new Setup {
          viewWithUnAuthorisedUser { result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/ated/unauthorised")
          }
        }
      }

      "Authorised users" must {

        "show the chargeable property details view if we have no id" in new Setup {
          viewWithAuthorisedUser(None) {
            result =>
              status(result) must be(OK)
              val document = Jsoup.parse(contentAsString(result))
              document.title() must be(TitleBuilder.buildTitle("Find the property’s address"))
              assert(document.getElementById("service-info-list").text() === "Home Manage account Messages Help and contact")
          }
        }
      }
    }

    "find" must {
      "unauthorised users" must {

        "respond with a redirect" in new Setup {
          findWithUnAuthorisedUser { result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/ated/unauthorised")
          }
        }
      }

      "submitting an invalid request should fail and return to the search page" in new Setup {
        val searchCriteria: AddressLookup = AddressLookup("", None)
        when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
        findWithAuthorisedUser(None, FakeRequest().withMethod("POST").withFormUrlEncodedBody("postcode" -> ""), AddressSearchResults(searchCriteria, Nil)) {
          result =>
            status(result) must be(BAD_REQUEST)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildErrorTitle("Find the property’s address"))
        }
      }

      "submitting a valid request should that returns no search results should show this on the screen" in new Setup {
        val searchCriteria: AddressLookup = AddressLookup("XX1 1XX", None)
        findWithAuthorisedUser(None, FakeRequest().withMethod("POST").withFormUrlEncodedBody("postcode" -> "XX1 1XX"), AddressSearchResults(searchCriteria, Nil)) {
          result =>
            status(result) must be(OK)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildTitle("Select the address of the property"))
            document.getElementById("no-address-found").text() must include("No addresses were found for this postcode")
        }
      }

      "submitting a valid request with postcode with spaces should be accepted and move to results page" in new Setup {
        val searchCriteria: AddressLookup = AddressLookup("X X 1 1 X X", None)
        findWithAuthorisedUser(None, FakeRequest().withMethod("POST").withFormUrlEncodedBody("postcode" -> "X X 1 1 X X"), AddressSearchResults(searchCriteria, Nil)) {
          result =>
            status(result) must be(OK)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildTitle("Select the address of the property"))
            document.getElementById("no-address-found").text() must include("No addresses were found for this postcode")
        }
      }

      "submitting a valid request should lookup search results and return them to the screen" in new Setup {
        val searchCriteria: AddressLookup = AddressLookup("XX1 1XX", None)
        val results = List(address1, address2, address3)
        when(mockBackLinkCacheService.fetchAndGetBackLink(ArgumentMatchers.any())(using ArgumentMatchers.any())).thenReturn(Future.successful(None))
        findWithAuthorisedUser(None, FakeRequest().withMethod("POST").withFormUrlEncodedBody("postcode" -> "XX1 1XX"), AddressSearchResults(searchCriteria, results)) {
          result =>
            status(result) must be(OK)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildTitle("Select the address of the property"))
            document.getElementById("no-address-found") must be(null)
        }
      }
    }
    
    "manualAddressRedirect" must {

      "redirect to the manual address page" in new Setup {
        manualAddressRedirect(Some("1")) {
          result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/ated/liability/create/address/view/1")
        }
      }

      "redirect to the manual address page when we have no id" in new Setup {
        manualAddressRedirect(None) {
          result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/ated/liability/create/address/2015")
        }
      }
    }

    "save" must {
      "unauthorised users" must {

        "respond with a redirect" in new Setup {
          saveWithUnAuthorisedUser { result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/ated/unauthorised")
          }
        }
      }

      "submitting an invalid request should fail and return to the search results page" in new Setup {
        val searchCriteria: AddressLookup = AddressLookup("XX1 1XX", None)
        val searchResults: AddressSearchResults =  AddressSearchResults(searchCriteria, Nil)
        saveWithAuthorisedUser(None, periodKey, FakeRequest().withMethod("POST").withFormUrlEncodedBody("selected" -> ""), Some(searchResults), None) {
          result =>
            status(result) must be(BAD_REQUEST)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildErrorTitle("Select the address of the property"))
        }
      }

      "submitting an invalid request should fail and return to the search results page even with no cached data" in new Setup {
        saveWithAuthorisedUser(None, periodKey, FakeRequest().withMethod("POST").withFormUrlEncodedBody("selected" -> ""), None, None) {
          result =>
            status(result) must be(BAD_REQUEST)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildErrorTitle("Select the address of the property"))
        }
      }

      "submitting a valid request should fail if we don't find the property" in new Setup {
        val searchCriteria: AddressLookup = AddressLookup("XX1 1XX", None)
        val results: AddressSearchResults = AddressSearchResults(searchCriteria,List(address1, address2, address3))
        saveWithAuthorisedUser(None, periodKey, FakeRequest().withMethod("POST").withFormUrlEncodedBody("selected" -> "1"), Some(results), None) {
          result =>
            status(result) must be(BAD_REQUEST)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildErrorTitle("Select the address of the property"))
        }
      }

      "submitting a valid request should fail if we don't find the property and hae no cached data" in new Setup {
        saveWithAuthorisedUser(None, periodKey, FakeRequest().withMethod("POST").withFormUrlEncodedBody("selected" -> "1"), None, None) {
          result =>
            status(result) must be(BAD_REQUEST)
            val document = Jsoup.parse(contentAsString(result))
            document.title() must be(TitleBuilder.buildErrorTitle("Select the address of the property"))
        }
      }

      "submitting a valid request should create a new return if we have no Id" in new Setup {
        val value = 2015
        val foundProperty: PropertyDetailsAddress = PropertyDetailsAddress("", "", None, None, None)
        when(mockPropertyDetailsService.createDraftPropertyDetailsAddress
        (ArgumentMatchers.eq(value), ArgumentMatchers.eq(foundProperty))(using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful("newId"))
        when(mockBackLinkCacheService.saveBackLink(ArgumentMatchers.any(), ArgumentMatchers.any())(using ArgumentMatchers.any()))
          .thenReturn(Future.successful(None))
        saveWithAuthorisedUser(None, periodKey, FakeRequest().withMethod("POST").withFormUrlEncodedBody("selected" -> "1"), None, Some(foundProperty)) {
          result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/ated/liability/confirm-address/view/")
        }
      }

      "submitting a valid request should update a return if we have an Id" in new Setup {
        val foundProperty: PropertyDetailsAddress = PropertyDetailsAddress("", "", None, None, None)
        when(mockPropertyDetailsService.saveDraftPropertyDetailsAddress
        (ArgumentMatchers.any(), ArgumentMatchers.eq(foundProperty))(using ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful("1"))
        when(mockBackLinkCacheService.saveBackLink(ArgumentMatchers.any(), ArgumentMatchers.any())(using ArgumentMatchers.any()))
          .thenReturn(Future.successful(None))
        saveWithAuthorisedUser(Some("1"), periodKey, FakeRequest().withMethod("POST").withFormUrlEncodedBody("selected" -> "1"), None, Some(foundProperty)) {
          result =>
            status(result) must be(SEE_OTHER)
            redirectLocation(result).get must include("/ated/liability/confirm-address/view/")
        }
      }
    }
  }
}
