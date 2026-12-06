package com.novelrealm.module.social.follow;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.social.member.MemberSummaryResponse;
import com.novelrealm.platform.web.CursorPageResponse;

@RestController
@RequestMapping("/api")
class MemberFollowController {

    private final MemberFollowService follows;
    private final MemberListService lists;

    MemberFollowController(MemberFollowService follows, MemberListService lists) {
        this.follows = follows;
        this.lists = lists;
    }

    @GetMapping("/members/search")
    CursorPageResponse<MemberSummaryResponse> search(@RequestParam String q, @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return lists.search(auth.getName(), q, cursor, limit);
    }

    @PutMapping("/me/following/{memberId}")
    MemberFollowResponse follow(@PathVariable long memberId, Authentication auth) {
        return follows.follow(auth.getName(), memberId);
    }

    @DeleteMapping("/me/following/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollow(@PathVariable long memberId, Authentication auth) {
        follows.remove(auth.getName(), memberId, false);
    }

    @DeleteMapping("/me/followers/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeFollower(@PathVariable long memberId, Authentication auth) {
        follows.remove(auth.getName(), memberId, true);
    }

    @PutMapping("/me/follow-requests/{memberId}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accept(@PathVariable long memberId, Authentication auth) {
        follows.decide(auth.getName(), memberId, true);
    }

    @DeleteMapping("/me/follow-requests/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void refuse(@PathVariable long memberId, Authentication auth) {
        follows.decide(auth.getName(), memberId, false);
    }

    @GetMapping("/me/follow-requests")
    CursorPageResponse<MemberSummaryResponse> requests(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @Nullable String cursor, @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return lists.list(auth.getName(), 0, MemberListService.ListKind.RECEIVED, q, cursor, limit);
    }

    @GetMapping("/me/follow-requests/sent")
    CursorPageResponse<MemberSummaryResponse> sentRequests(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @Nullable String cursor, @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return lists.list(auth.getName(), 0, MemberListService.ListKind.SENT, q, cursor, limit);
    }

    @GetMapping("/me/follow-requests/summary")
    FollowRequestSummaryResponse requestSummary(Authentication auth) {
        return lists.requestSummary(auth.getName());
    }

    @GetMapping("/members/{id}/followers-you-know")
    CursorPageResponse<MemberSummaryResponse> knownFollowers(@PathVariable long id, @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @Nullable String cursor, @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return lists.list(auth.getName(), id, MemberListService.ListKind.KNOWN, q, cursor, limit);
    }

    @GetMapping("/members/{id}/followers")
    CursorPageResponse<MemberSummaryResponse> followers(@PathVariable long id, @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @Nullable String cursor, @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return lists.list(auth.getName(), id, MemberListService.ListKind.FOLLOWERS, q, cursor, limit);
    }

    @GetMapping("/members/{id}/following")
    CursorPageResponse<MemberSummaryResponse> following(@PathVariable long id, @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @Nullable String cursor, @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return lists.list(auth.getName(), id, MemberListService.ListKind.FOLLOWING, q, cursor, limit);
    }
}
