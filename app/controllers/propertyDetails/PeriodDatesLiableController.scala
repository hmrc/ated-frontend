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

import config.ApplicationConfig
import controllers.ControllerIds
import controllers.auth.{AuthAction, ClientHelper}
import forms.PropertyDetailsForms
import forms.PropertyDetailsForms.*

import javax.inject.Inject
import models.*
import play.api.i18n.{I18nSupport, Messages, MessagesImpl}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.*
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendController
import utils.AtedUtils
import utils.AtedUtils.{EDIT_FROM_SUMMARY, isPrevReturn}

import scala.concurrent.{ExecutionContext, Future}

class PeriodDatesLiableController @Inject()(mcc: MessagesControllerComponents,
                                            authAction: AuthAction,
                                            propertyDetailsTaxAvoidanceSchemeController: PropertyDetailsTaxAvoidanceSchemeController,
                                            propertyDetailsSummaryController: PropertyDetailsSummaryController,
                                            serviceInfoService: ServiceInfoService,
                                            val propertyDetailsService: PropertyDetailsService,
                                            val dataCacheService: DataCacheService,
                                            val backLinkCacheService: BackLinkCacheService,
                                            template: views.html.propertyDetails.periodDatesLiable)
                                           (using val appConfig: ApplicationConfig)
  extends FrontendController(mcc) with PropertyDetailsHelpers with ClientHelper with I18nSupport with ControllerIds{

  given ec: ExecutionContext = mcc.executionContext

  val controllerId: String = "PeriodDatesLiableController"

  given messages: Messages = MessagesImpl(mcc.langs.availables.head, messagesApi)

  val dateFields = Seq(("startDate", Messages("ated.property-details-period.datesLiable.startDate.messageKey")),
    ("endDate", Messages("ated.property-details-period.datesLiable.endDate.messageKey")))

  def view(id: String, addOption: Option[String] = None, mode: Option[String] = None): Action[AnyContent] = Action.async { implicit request =>
    authAction.authorisedAction { implicit authContext =>
      ensureClientContext {
        serviceInfoService.getPartial.flatMap { serviceInfoContent =>
          propertyDetailsCacheResponse(id) {
            case PropertyDetailsCacheSuccessResponse(propertyDetails) =>
              val liabilityPeriod = propertyDetails.period.flatMap(_.liabilityPeriods.headOption)

              val filledForm = liabilityPeriod match {
                case Some(lineItem) => periodDatesLiableForm.fill(PropertyDetailsDatesLiable(Some(lineItem.startDate), Some(lineItem.endDate)))
                case _ => periodDatesLiableForm
              }
              getBackLink(id, addOption, mode).map { backLink =>
                Ok(template(id, propertyDetails.periodKey, filledForm,
                  getTitle(addOption), addOption, mode, serviceInfoContent, backLink))
              }
          }
        }
      }
    }
  }

  def add(id: String, periodKey: Int, mode: Option[String]): Action[AnyContent] = Action.async { implicit request =>
    authAction.authorisedAction { implicit authContext =>
      ensureClientContext {
        serviceInfoService.getPartial.flatMap { serviceInfoContent =>
          val addOption = Some("add")
          getBackLink(id, addOption, mode).map { backLink =>
            Ok(template(id, periodKey, periodDatesLiableForm,
              getTitle(addOption), addOption, mode, serviceInfoContent, backLink))
          }
        }
      }
    }
  }

  def save(id: String, periodKey: Int, addOption: Option[String] = None, mode: Option[String]): Action[AnyContent] = Action.async { implicit request =>
    authAction.authorisedAction { implicit authContext =>
      serviceInfoService.getPartial.flatMap { serviceInfoContent =>
        propertyDetailsCacheResponse(id) {
          case PropertyDetailsCacheSuccessResponse(propertyDetails) =>
            val lineItems = propertyDetails.period.map(_.liabilityPeriods).getOrElse(Nil) ++ propertyDetails.period.map(_.reliefPeriods).getOrElse(Nil)
            val cleanedData = AtedUtils.trimDateFields(
              request.body.asFormUrlEncoded.getOrElse(Map.empty)
            )

            PropertyDetailsForms.validatePropertyDetailsDatesLiable(periodKey, periodDatesLiableForm.bindFromRequest(cleanedData), mode.contains("add"), lineItems, dateFields).fold(
              formWithError => {
                getBackLink(id, addOption, mode).map { backLink =>
                  BadRequest(template(id, periodKey, formWithError,
                    getTitle(addOption), addOption, mode, serviceInfoContent, backLink))
                }
              },
              propertyDetails => {
                addOption match {
                  case Some("add") =>
                    for {
                      _ <- propertyDetailsService.addDraftPropertyDetailsDatesLiable(id, propertyDetails)
                    } yield {
                      Redirect(controllers.propertyDetails.routes.PeriodsInAndOutReliefController.view(id, mode))
                    }
                  case _ =>
                    for {
                      _ <- propertyDetailsService.saveDraftPropertyDetailsDatesLiable(id, propertyDetails)
                      result <- if (mode.contains(EDIT_FROM_SUMMARY)) {
                        ensureClientContext(redirectWithBackLink(
                          propertyDetailsSummaryController.controllerId,
                          controllers.propertyDetails.routes.PropertyDetailsSummaryController.view(id),
                          Some(controllers.propertyDetails.routes.PeriodDatesLiableController.view(id, mode).url)
                        ))
                      } else {
                        ensureClientContext(redirectWithBackLink(
                          propertyDetailsTaxAvoidanceSchemeController.controllerId,
                          controllers.propertyDetails.routes.PropertyDetailsTaxAvoidanceSchemeController.view(id, mode),
                          Some(controllers.propertyDetails.routes.PeriodDatesLiableController.view(id, mode).url)
                        ))
                      }
                    } yield {
                      result
                    }
                }
              }
            )
        }
      }
    }
  }

  private def getBackLink(id: String, addOption: Option[String], mode: Option[String])(using hc: HeaderCarrier) = {
    addOption match {
      case Some("add") => Future.successful(Some(controllers.propertyDetails.routes.PeriodsInAndOutReliefController.view(id, mode).url))
      case _ => currentBackLink
    }
  }

  private def getTitle(addOption: Option[String]) = {
    addOption match {
      case Some("add") => "ated.property-details-period.datesLiable.add.title"
      case _ => "ated.property-details-period.datesLiable.title"
    }
  }

}
