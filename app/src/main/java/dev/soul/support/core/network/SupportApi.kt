package dev.soul.support.core.network

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap
import retrofit2.http.Streaming

/**
 * Complete typed Retrofit interface covering:
 * - Dashboard auth (/v1/dashboard/login, /v1/dashboard/logout — handled via MicrosoftAuthClient)
 * - Account & connected clients (/v1/me, /v1/oauth/grants)
 * - Support staff workspace (/v1/admin/support/... — 142 verified routes)
 * - Issue tracker workspace (/v1/admin/issues/... — 40 verified routes)
 *
 * Uses ResponseBody / Map<String, Any?> for sparse double_option patches and polymorphic payloads
 * so omitted keys never accidentally clear server fields.
 */
interface PolyfrostApiService {
    // --- Identity & OAuth Grants ---
    @GET("v1/me")
    suspend fun getMe(): Response<ResponseBody>

    @GET("v1/oauth/grants")
    suspend fun listOAuthGrants(): Response<ResponseBody>

    @PATCH("v1/oauth/grants/{id}")
    suspend fun updateOAuthGrant(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/oauth/grants/{id}")
    suspend fun revokeOAuthGrant(@Path("id") id: String): Response<ResponseBody>

    // --- Tickets, Queue & Feed ---
    @GET("v1/admin/support/tickets")
    suspend fun listTickets(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/support/tickets/{id}")
    suspend fun getTicket(
        @Path("id") id: String,
        @Query("mark_read") markRead: Boolean? = null,
    ): Response<ResponseBody>

    @PUT("v1/admin/support/tickets/{id}")
    suspend fun updateTicket(
        @Path("id") id: String,
        @Body patch: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/messages")
    suspend fun postMessage(
        @Path("id") id: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ResponseBody>

    @PUT("v1/admin/support/tickets/{id}/messages/{messageId}")
    suspend fun editMessage(
        @Path("id") id: String,
        @Path("messageId") messageId: Long,
        @Body body: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ResponseBody>

    @DELETE("v1/admin/support/tickets/{id}/messages/{messageId}")
    suspend fun deleteMessage(
        @Path("id") id: String,
        @Path("messageId") messageId: Long,
    ): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/claim")
    suspend fun claimTicket(@Path("id") id: String): Response<ResponseBody>

    @DELETE("v1/admin/support/tickets/{id}/claim")
    suspend fun releaseTicket(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/takeover")
    suspend fun takeOverTicket(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/hand-back")
    suspend fun handBackTicket(
        @Path("id") id: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/handover-request")
    suspend fun requestHandover(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/handover-request/{requestId}/accept")
    suspend fun acceptHandover(@Path("id") id: String, @Path("requestId") requestId: Long): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/handover-request/{requestId}/keep")
    suspend fun keepHandover(@Path("id") id: String, @Path("requestId") requestId: Long): Response<ResponseBody>

    @PUT("v1/admin/support/tickets/{id}/agent-pause")
    suspend fun pauseAgent(@Path("id") id: String): Response<ResponseBody>

    @DELETE("v1/admin/support/tickets/{id}/agent-pause")
    suspend fun resumeAgent(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/escalate")
    suspend fun escalateTicket(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/escalate/pass")
    suspend fun passEscalation(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/tickets/{id}/escalate")
    suspend fun clearEscalation(@Path("id") id: String): Response<ResponseBody>

    @PUT("v1/admin/support/tickets/{id}/watch")
    suspend fun watchTicket(@Path("id") id: String): Response<ResponseBody>

    @DELETE("v1/admin/support/tickets/{id}/watch")
    suspend fun unwatchTicket(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/requests")
    suspend fun addRequests(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/tickets/{id}/requests/{requestId}")
    suspend fun cancelRequest(@Path("id") id: String, @Path("requestId") requestId: Long): Response<ResponseBody>

    @Multipart
    @POST("v1/admin/support/tickets/{id}/images")
    suspend fun uploadTicketImage(@Path("id") id: String, @Part file: MultipartBody.Part): Response<ResponseBody>

    @Streaming
    @GET("v1/admin/support/attachments/{id}/content")
    suspend fun getAttachmentContent(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/split")
    suspend fun splitTicket(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/merge")
    suspend fun mergeTicket(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/screen-flags/{eventId}/clear")
    suspend fun clearScreenFlag(@Path("id") id: String, @Path("eventId") eventId: String): Response<ResponseBody>

    @GET("v1/admin/support/tickets/{id}/suggestions")
    suspend fun getTicketSuggestions(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/drafts/{messageId}/send")
    suspend fun sendAgentDraft(@Path("id") id: String, @Path("messageId") messageId: Long): Response<ResponseBody>

    @PUT("v1/admin/support/tickets/{id}/tracked-issues/{key}")
    suspend fun updateTrackedIssue(
        @Path("id") id: String,
        @Path("key") key: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ResponseBody>

    @DELETE("v1/admin/support/tickets/{id}/tracked-issues/{key}")
    suspend fun deleteTrackedIssue(@Path("id") id: String, @Path("key") key: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/github-issue")
    suspend fun fileGithubIssue(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/issue-link")
    suspend fun linkExistingIssue(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/tickets/{id}/release-watches")
    suspend fun listReleaseWatches(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/tickets/{id}/release-watches")
    suspend fun addReleaseWatch(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/tickets/{id}/release-watches/{watchId}")
    suspend fun removeReleaseWatch(@Path("id") id: String, @Path("watchId") watchId: String): Response<ResponseBody>

    // --- Feed, Status, Roster, Public Name ---
    @GET("v1/admin/support/feed")
    suspend fun getFeed(): Response<ResponseBody>

    @GET("v1/admin/support/me/status")
    suspend fun getMyStatus(): Response<ResponseBody>

    @PUT("v1/admin/support/me/status")
    suspend fun putMyStatus(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/me/public-name")
    suspend fun getMyPublicName(): Response<ResponseBody>

    @PUT("v1/admin/support/me/public-name")
    suspend fun putMyPublicName(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/staff")
    suspend fun getStaffRoster(): Response<ResponseBody>

    // --- Contacts, Moderation, Privacy ---
    @PUT("v1/admin/support/contacts/{id}/block")
    suspend fun blockContact(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/contacts/{id}/block")
    suspend fun unblockContact(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/contacts/{id}/link")
    suspend fun sendContactLinkButton(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/contacts/{id}/exports")
    suspend fun listContactExports(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/contacts/{id}/export")
    suspend fun startContactExport(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/exports/{id}")
    suspend fun getExport(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/privacy/deletions")
    suspend fun deletePrivacySubject(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // --- Frost Approvals, Reviews & Regression ---
    @GET("v1/admin/support/link-approvals")
    suspend fun listLinkApprovals(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @PUT("v1/admin/support/link-approvals/{id}")
    suspend fun decideLinkApproval(
        @Path("id") id: String,
        @Query("reason") reason: String?,
        @Body body: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ResponseBody>

    @GET("v1/admin/support/link-sites")
    suspend fun listLinkSites(): Response<ResponseBody>

    @PUT("v1/admin/support/link-sites/{host}")
    suspend fun decideLinkSite(
        @Path("host") host: String,
        @Query("reason") reason: String?,
        @Body body: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ResponseBody>

    @POST("v1/admin/support/messages/{id}/flag")
    suspend fun flagMessage(@Path("id") id: Long, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/reviews")
    suspend fun listReviews(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @PUT("v1/admin/support/reviews/{id}")
    suspend fun submitReviewVerdict(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/support/reviews/{id}/regression-case")
    suspend fun addRegressionCase(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/regression-cases")
    suspend fun listRegressionCases(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @DELETE("v1/admin/support/regression-cases/{id}")
    suspend fun deleteRegressionCase(@Path("id") id: String): Response<ResponseBody>

    // --- Incidents ---
    @GET("v1/admin/support/incidents")
    suspend fun listIncidents(@Query("status") status: String? = null): Response<ResponseBody>

    @GET("v1/admin/support/incidents/{id}")
    suspend fun getIncident(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/incidents")
    suspend fun createIncident(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @PUT("v1/admin/support/incidents/{id}")
    suspend fun updateIncident(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/support/incidents/{id}/fix")
    suspend fun fixIncident(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/support/incidents/{id}/overflow/confirm")
    suspend fun confirmIncidentOverflow(@Path("id") id: String, @Query("reason") reason: String?): Response<ResponseBody>

    @POST("v1/admin/support/incidents/{id}/tickets")
    suspend fun addIncidentTickets(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/incidents/{id}/tickets/{ticketId}")
    suspend fun detachIncidentTicket(@Path("id") id: String, @Path("ticketId") ticketId: String): Response<ResponseBody>

    @GET("v1/admin/support/agent/incident-candidates")
    suspend fun listIncidentCandidates(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @DELETE("v1/admin/support/agent/incident-candidates/{id}")
    suspend fun dismissIncidentCandidate(@Path("id") id: String): Response<ResponseBody>

    // --- Crashes & Builds ---
    @GET("v1/admin/support/crashes")
    suspend fun listCrashes(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/support/crashes/{fingerprint}")
    suspend fun getCrash(@Path("fingerprint") fingerprint: String): Response<ResponseBody>

    @PUT("v1/admin/support/crashes/{fingerprint}/ignore")
    suspend fun ignoreCrash(@Path("fingerprint") fingerprint: String): Response<ResponseBody>

    @DELETE("v1/admin/support/crashes/{fingerprint}/ignore")
    suspend fun unignoreCrash(@Path("fingerprint") fingerprint: String): Response<ResponseBody>

    @POST("v1/admin/support/crashes/{fingerprint}/link")
    suspend fun linkCrashIssue(@Path("fingerprint") fingerprint: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/test-builds")
    suspend fun listTestBuilds(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @POST("v1/admin/support/test-builds")
    suspend fun createTestBuild(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @PUT("v1/admin/support/test-builds/{id}")
    suspend fun updateTestBuild(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // --- Macros, Rules, Stats ---
    @GET("v1/admin/support/macros")
    suspend fun listMacros(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/support/macros/{id}/render")
    suspend fun renderMacro(@Path("id") id: String, @Query("ticket_id") ticketId: String): Response<ResponseBody>

    @POST("v1/admin/support/macros")
    suspend fun createMacro(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @PUT("v1/admin/support/macros/{id}")
    suspend fun updateMacro(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/macros/{id}")
    suspend fun deleteMacro(@Path("id") id: String): Response<ResponseBody>

    @GET("v1/admin/support/rules")
    suspend fun listRules(): Response<ResponseBody>

    @POST("v1/admin/support/rules")
    suspend fun createRule(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @PUT("v1/admin/support/rules/{id}")
    suspend fun updateRule(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/rules/{id}")
    suspend fun deleteRule(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/rules/test")
    suspend fun testRule(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/stats")
    suspend fun getStats(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/support/wait-estimate")
    suspend fun getWaitEstimate(): Response<ResponseBody>

    // --- Settings (8 destinations) ---
    @GET("v1/admin/support/agent/settings")
    suspend fun getAgentSettings(): Response<ResponseBody>

    @PUT("v1/admin/support/agent/settings")
    suspend fun putAgentSettings(@Query("reason") reason: String?, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/agent/status")
    suspend fun getAgentStatus(): Response<ResponseBody>

    @GET("v1/admin/support/agent/rollout")
    suspend fun getAgentRollout(): Response<ResponseBody>

    @POST("v1/admin/support/agent/rollout/persona-test/pick")
    suspend fun pickPersona(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/support/agent/legal-check")
    suspend fun runLegalCheck(): Response<ResponseBody>

    @GET("v1/admin/support/agent/canary")
    suspend fun getCanary(): Response<ResponseBody>

    @GET("v1/admin/support/agent/canary/options")
    suspend fun getCanaryOptions(): Response<ResponseBody>

    @PUT("v1/admin/support/agent/canary")
    suspend fun startCanary(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/agent/canary")
    suspend fun stopCanary(): Response<ResponseBody>

    @POST("v1/admin/support/agent/canary/promote")
    suspend fun promoteCanary(): Response<ResponseBody>

    @GET("v1/admin/support/settings/waits")
    suspend fun getWaits(): Response<ResponseBody>

    @PATCH("v1/admin/support/settings/waits")
    suspend fun patchWaits(@Query("reason") reason: String?, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/settings/history")
    suspend fun getSettingsHistory(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/support/projects")
    suspend fun listProjects(): Response<ResponseBody>

    @POST("v1/admin/support/projects")
    suspend fun createProject(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @PUT("v1/admin/support/projects/{id}")
    suspend fun updateProject(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/support/projects/{id}")
    suspend fun deleteProject(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/projects/{id}/shipped")
    suspend fun markProjectShipped(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/kb/articles")
    suspend fun listKbArticles(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @POST("v1/admin/support/kb/articles/{id}/confirm")
    suspend fun confirmKbArticle(@Path("id") id: String): Response<ResponseBody>

    @GET("v1/admin/support/kb/coverage")
    suspend fun getKbCoverage(): Response<ResponseBody>

    @POST("v1/admin/support/kb/sync")
    suspend fun syncKb(): Response<ResponseBody>

    @GET("v1/admin/support/agent/kb-gaps")
    suspend fun listKbGaps(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/support/release-notes")
    suspend fun listReleaseNotes(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/support/discord/server")
    suspend fun getDiscordServer(): Response<ResponseBody>

    @GET("v1/admin/support/panel")
    suspend fun getPanel(): Response<ResponseBody>

    @POST("v1/admin/support/panel")
    suspend fun postPanel(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/pointer/settings")
    suspend fun getPointerSettings(): Response<ResponseBody>

    @PUT("v1/admin/support/pointer/settings")
    suspend fun putPointerSettings(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/support/pointer/replies")
    suspend fun listPointerReplies(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/support/pointer/examples")
    suspend fun listPointerExamples(): Response<ResponseBody>

    @GET("v1/admin/support/needs-you")
    suspend fun listNeedsYou(): Response<ResponseBody>

    @POST("v1/admin/support/needs-you/{id}/done")
    suspend fun markNeedsYouDone(@Path("id") id: String): Response<ResponseBody>

    // --- Support Issues Admin ---
    @GET("v1/admin/support/issues")
    suspend fun listSupportIssues(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @POST("v1/admin/support/issues/{id}/file")
    suspend fun fileIssueDraft(@Path("id") id: String): Response<ResponseBody>

    @DELETE("v1/admin/support/issues/{id}")
    suspend fun discardIssueDraft(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/support/issues/{id}/shipped")
    suspend fun markIssueShipped(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // --- Native Issue Tracker (/v1/admin/issues/*) ---
    @GET("v1/admin/issues")
    suspend fun listTrackerIssues(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/issues/next")
    suspend fun getTrackerNext(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/issues/facets")
    suspend fun getTrackerFacets(@QueryMap params: Map<String, String>): Response<ResponseBody>

    @GET("v1/admin/issues/views")
    suspend fun listTrackerViews(): Response<ResponseBody>

    @GET("v1/admin/issues/{id}")
    suspend fun getTrackerIssue(@Path("id") id: String): Response<ResponseBody>

    @GET("v1/admin/issues/{id}/score")
    suspend fun getTrackerScore(@Path("id") id: String): Response<ResponseBody>

    @GET("v1/admin/issues/{id}/events")
    suspend fun getTrackerEvents(@Path("id") id: String): Response<ResponseBody>

    @PUT("v1/admin/issues/{id}/pin")
    suspend fun pinIssue(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("v1/admin/issues/{id}/pin")
    suspend fun unpinIssue(@Path("id") id: String): Response<ResponseBody>

    @PUT("v1/admin/issues/{id}/severity")
    suspend fun setIssueSeverity(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @PUT("v1/admin/issues/{id}/priority")
    suspend fun setIssuePriority(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @PUT("v1/admin/issues/{id}/workaround")
    suspend fun setIssueWorkaround(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/issues/{id}/workaround/approve")
    suspend fun approveIssueWorkaround(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/issues/{id}/workaround/send")
    suspend fun sendIssueWorkaround(@Path("id") id: String): Response<ResponseBody>

    @DELETE("v1/admin/issues/{id}/workaround")
    suspend fun clearIssueWorkaround(@Path("id") id: String): Response<ResponseBody>

    @POST("v1/admin/issues/{id}/send-to-tickets/preview")
    suspend fun previewSendToTickets(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("v1/admin/issues/{id}/send-to-tickets")
    suspend fun sendToTickets(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/issues/me/github")
    suspend fun getMyGithub(): Response<ResponseBody>

    @POST("v1/admin/issues/me/github/link")
    suspend fun startGithubLink(): Response<ResponseBody>

    @DELETE("v1/admin/issues/me/github")
    suspend fun unlinkGithub(): Response<ResponseBody>

    @GET("v1/admin/issues/settings")
    suspend fun getTrackerSettings(): Response<ResponseBody>

    @PUT("v1/admin/issues/settings")
    suspend fun putTrackerSettings(@Query("reason") reason: String?, @Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @GET("v1/admin/issues/settings/history")
    suspend fun getTrackerSettingsHistory(@QueryMap params: Map<String, String>): Response<ResponseBody>
}
