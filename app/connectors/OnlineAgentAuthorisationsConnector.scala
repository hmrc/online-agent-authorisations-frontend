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

package connectors

import config.FrontendAppConfig
import models.{AddItemRequest, AddItemResponse, AgentListCounts, GetItemsResponse}
import play.api.libs.json.Json
import play.api.libs.ws.writeableOf_JsValue
import uk.gov.hmrc.http.HttpReads.Implicits.*
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.http.{HeaderCarrier, StringContextOps}

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class OnlineAgentAuthorisationsConnector @Inject()(
                                                    http: HttpClientV2,
                                                    config: FrontendAppConfig
                                                  )(implicit ec: ExecutionContext) {

  private val baseUrl: String = config.onlineAgentAuthorisationsUrl

  
  def countAgentLists(agentCode: String)(implicit hc: HeaderCarrier): Future[AgentListCounts] =
    http
      .post(url"$baseUrl/online-agent-authorisations/count-agent-lists")
      .withBody(Json.obj("agentCode" -> agentCode))
      .execute[AgentListCounts]
  
  def getItems(agentCode: String, status: Int, startCount: Int, incCount: Int)(implicit hc: HeaderCarrier): Future[GetItemsResponse] =
    http
      .post(url"$baseUrl/online-agent-authorisations/get-items")
      .withBody(Json.obj("agentId" -> agentCode, "status" -> status, "startCount" -> startCount, "incCount" -> incCount))
      .execute[GetItemsResponse]

  def addItem(request: AddItemRequest)(implicit hc: HeaderCarrier): Future[AddItemResponse] =
    http
      .post(url"$baseUrl/online-agent-authorisations/add-item")
      .withBody(Json.toJson(request))
      .execute[AddItemResponse]
}
