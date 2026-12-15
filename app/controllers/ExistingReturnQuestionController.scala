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

import config.ApplicationConfig
import controllers.auth.{AuthAction, ClientHelper}
import forms.AtedForms.{YesNoQuestion, YesNoQuestionExistingReturnsForm}

import javax.inject.Inject
import models.SelectPeriod
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.{DataCacheService, ServiceInfoService}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendController
import utils.AtedConstants.{ExistingReturnQuestionFormId, RetrieveSelectPeriodFormId}
import utils.ReferrerUtils

import scala.concurrent.{ExecutionContext, Future}

class ExistingReturnQuestionController @Inject()(mcc: MessagesControllerComponents,
                                                 authAction: AuthAction,
                                                 serviceInfoService: ServiceInfoService,
                                                 val dataCacheService: DataCacheService,
                                                 template: views.html.confirmPastReturn)
                                                (using val appConfig: ApplicationConfig)

  extends FrontendController(mcc) with ClientHelper {

  given ec: ExecutionContext = mcc.executionContext

  def view(periodKey: Int, returnType: String): Action[AnyContent] = Action.async { implicit request =>
    authAction.authorisedAction { implicit authContext =>
      ensureClientContext {
        serviceInfoService.getPartial.flatMap { serviceInfoContent =>

          val backLink = if (request.headers.get("referer").getOrElse("").endsWith("editSubmitted")) {
            ReferrerUtils.asRelativeUrl(request.headers.get("referer").get)
          } else {
            getBackLink(periodKey, returnType)
          }

          dataCacheService
            .fetchAndGetData[YesNoQuestion](ExistingReturnQuestionFormId)
            .map { cachedAnswer =>

              val form = cachedAnswer match {
                case Some(answer) =>
                  new YesNoQuestionExistingReturnsForm()
                    .yesNoQuestionForm
                    .fill(answer)

                case None =>
                  new YesNoQuestionExistingReturnsForm()
                    .yesNoQuestionForm
              }

              Ok(
                template(
                  form,
                  periodKey,
                  returnType,
                  serviceInfoContent,
                  backLink
                )
              )
            }
        }
      }
    }
  }

  def submit(periodKey: Int, returnType: String): Action[AnyContent] = Action.async { implicit request =>
    authAction.authorisedAction { implicit authContext =>
      ensureClientContext {
        serviceInfoService.getPartial.flatMap { serviceInfoContent =>
          dataCacheService.saveFormData[SelectPeriod](RetrieveSelectPeriodFormId, SelectPeriod(Some(periodKey.toString)))
          val form = new YesNoQuestionExistingReturnsForm
          form.yesNoQuestionForm.bindFromRequest().fold(
            formWithError =>
              Future.successful(BadRequest(template(formWithError, periodKey, returnType, serviceInfoContent, getBackLink(periodKey, returnType)))
              ),
            data => {

              dataCacheService
                .saveFormData[YesNoQuestion](
                  ExistingReturnQuestionFormId,
                  data
                )
                .flatMap { _ =>

                  val existingPastReturn = data.yesNo.getOrElse(false)

                  if (existingPastReturn) {
                    Future.successful(
                      Redirect(
                        controllers.propertyDetails.routes
                          .SelectExistingReturnAddressController
                          .view(periodKey, returnType)
                      )
                    )
                  } else {
                    Future.successful(
                      Redirect(
                        controllers.propertyDetails.routes
                          .AddressLookupController
                          .view(None, periodKey)
                      )
                    )
                  }
                }
            }
          )
        }
      }
    }
  }

  private def getBackLink(periodKey: Int, returnType: String) = Some(controllers.routes.ReturnTypeController.view(periodKey).url)
}

