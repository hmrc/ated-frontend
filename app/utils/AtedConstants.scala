/*
 * Copyright 2023 HM Revenue & Customs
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

package utils

object AtedConstants {

  val IdentifierArn: String = "arn"
  val IdentifierSafeId: String = "safeid"
  val SubmitReturnsResponseFormId: String = "submit-returns-response-Id"
  val AlreadySubmittedReturnsResponseFormId: String = "already-submitted-returns-response-Id"
  val SubmitEditedLiabilityReturnsResponseFormId: String = "submit-edited-liability-returns-response-Id"
  val RetrieveReturnsResponseId: String = "get-returns-response-Id"
  val PreviousReturnsDetailsList: String = "previous-return-details-list"
  val RetrieveSubscriptionDataId: String = "get-subscription-data-response-Id"
  val RetrieveSelectPeriodFormId: String = "get-selected-period-Id"
  val RetrieveReturnTypeFormId: String = "get-selected-return-type-Id"
  val ExistingReturnQuestionFormId: String = "existing-return-question"
  val DelegatedClientAtedRefNumber: String = "delegatedClientAtedRefNumber"
  val HasPropertyBeenRevalued: String = "hasPropertyBeenRevalued"
  val FortyThousandValueDateOfChange: String = "dateOfChange"
  val propertyDetailsNewValuationValue: String = "PropertyDetailsNewValuationValue"
  val DateOfRevalueConstant: String = "dateOfRevalue"

  val AddressTypeCorrespondence: String = "Correspondence"
  val NewBuildFirstOccupiedDateKnown: String = "date-first-occupied-known"
  val NewBuildFirstOccupiedDate: String = "date-first-occupied"
  val NewBuildCouncilRegisteredDateKnown: String = "date-council-registered-known"

  val NewBuildCouncilRegisteredDate: String = "date-council-registered"
  val PeriodStartMonth: String = "4"

  val PeriodStartDay: String = "1"
  val ReliefReturnType: String = "relief"
  val LiabilityReturnType: String = "liability"

  val DisposeReturnType: String = "de-enveloped"
  lazy val FurtherReturnDec: String =  "ated.edit-liability.declaration.header.further"
  lazy val AmendedReturnDec: String =  "ated.edit-liability.declaration.header.amend"

  lazy val ChangeDetailsDec: String =  "ated.edit-liability.declaration.header.change"
  lazy val FurtherReturnSub: String =  "ated.edit-liability.declaration.submit.further"
  lazy val AmendedReturnSub: String =  "ated.edit-liability.declaration.submit.amend"

  lazy val ChangedReturnSub: String =  "ated.edit-liability.declaration.submit.change"
  val TypeReliefDraft: String = "Relief"
  val TypeLiabilityDraft: String = "Liability"
  val TypeChangeLiabilityDraft: String = "Change_Liability"

  val TypeDisposeLiabilityDraft: String = "Dispose_Liability"
  val Further: String = "F"
  val Amend: String = "A"
  val Change: String = "C"
  val SelectedPreviousReturn: String = "selected-previous-return"

  val draftType: String = "ated.draft"
  val submittedType: String = "ated.submitted"
  val editFromSummaryControllerId = "editFromSummaryControllerId"

}
