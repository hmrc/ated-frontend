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
import controllers.auth.{AuthAction, ClientHelper}
import forms.PropertyDetailsForms.*
import models.DateOfChange
import play.api.i18n.{Messages, MessagesImpl}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.*
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendController
import utils.AtedConstants.{FortyThousandValueDateOfChange, SelectedPreviousReturn}
import utils.AtedUtils
import utils.AtedUtils.EDIT_FROM_SUMMARY

import javax.inject.Inject
import scala.concurrent.ExecutionContext

class PropertyDetailsDateOfChangeController @Inject()(mcc: MessagesControllerComponents,
                                                      authAction: AuthAction,
                                                      serviceInfoService: ServiceInfoService,
                                                      template: views.html.propertyDetails.propertyDetailsDateOfChange,
                                                      val propertyDetailsService: PropertyDetailsService,
                                                      val backLinkCacheService: BackLinkCacheService,
                                                      val dataCacheService: DataCacheService,
                                                      newValuationController: PropertyDetailsNewValuationController)
                                                     (using val appConfig: ApplicationConfig)

  extends FrontendController(mcc) with PropertyDetailsHelpers with ClientHelper {

  given ec: ExecutionContext = mcc.executionContext

  val controllerId: String = "PropertyDetailsDateOfChangeController"

  def view(id: String, mode: Option[String] = None): Action[AnyContent] = Action.async { implicit request =>
    authAction.authorisedAction { implicit authContext =>
      ensureClientContext {
        serviceInfoService.getPartial.flatMap { serviceInfoContent =>
          propertyDetailsCacheResponse(id) {
            case PropertyDetailsCacheSuccessResponse(propertyDetails) =>
              currentBackLink.flatMap { backlink =>
                dataCacheService.fetchAndGetData[Boolean](SelectedPreviousReturn).flatMap { isPrevReturn =>
                  dataCacheService.fetchAndGetData[DateOfChange](FortyThousandValueDateOfChange).map { cachedDateOfChange =>
                    val dateOfChange = propertyDetails.value.flatMap(_.partAcqDispDate).orElse(cachedDateOfChange.flatMap(_.dateOfChange))
                    val modeView = if (!mode.contains(EDIT_FROM_SUMMARY)) {
                      AtedUtils.getEditSubmittedMode(propertyDetails, isPrevReturn)
                    } else {
                      mode
                    }
                    Ok(template(id,
                      propertyDetails.periodKey,
                      propertyDetailsDateOfChangeForm.fill(DateOfChange(dateOfChange)),
                      modeView,
                      serviceInfoContent,
                      backlink))
                  }
                }
              }
          }
        }
      }
    }
  }


  given messages: Messages = MessagesImpl(mcc.langs.availables.head, messagesApi)

  val dateFields: (String, String) = ("dateOfChange", messages("ated.property-details-value.dateOfChange.messageKey"))

  def save(id: String, periodKey: Int, mode: Option[String]): Action[AnyContent] = Action.async { implicit request =>
    authAction.authorisedAction { implicit authContext =>
      ensureClientContext {
        serviceInfoService.getPartial.flatMap { serviceInfoContent =>
          val cleanedData = AtedUtils.trimDateFields(
            request.body.asFormUrlEncoded.getOrElse(Map.empty)
          )
          validateDateOfChange(periodKey,propertyDetailsDateOfChangeForm.bindFromRequest(cleanedData), dateFields).fold(
            formWithError => {
              currentBackLink.map(backLink => BadRequest(template(id, periodKey, formWithError, mode, serviceInfoContent, backLink)))
            },
            dateOfChange => {
              dataCacheService.saveFormData[DateOfChange](FortyThousandValueDateOfChange, dateOfChange)
              for {
                FortyThousandValueDateOfChange <- dataCacheService.fetchAndGetData[DateOfChange](FortyThousandValueDateOfChange)
              } yield {
                DateOfChange(
                  dateOfChange = FortyThousandValueDateOfChange.flatMap(_.dateOfChange)
                )
              }
              for {
                _ <- propertyDetailsService.saveDraftPropertyDetailsFortyThousandValueDateOfChange(id, dateOfChange)
                result <-
                  redirectWithBackLink(
                    newValuationController.controllerId,
                    controllers.propertyDetails.routes.PropertyDetailsNewValuationController.view(id, mode),
                    Some(controllers.propertyDetails.routes.PropertyDetailsDateOfChangeController.view(id, mode).url)
                  )
              } yield result
            }
          )
        }
      }
    }
  }
}
