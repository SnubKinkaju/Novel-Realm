package com.novelrealm.module.reading.novel;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.reading.mark.ChapterMarksRequest;
import com.novelrealm.module.reading.mark.ChapterMarksService;
import com.novelrealm.module.reading.resume.NovelResumeResponse;
import com.novelrealm.module.reading.progress.NovelResumeService;
import com.novelrealm.module.reading.view.ChapterListViewResponse;
import com.novelrealm.module.reading.view.ChapterListViewService;
import com.novelrealm.module.reading.view.ChapterViewRequest;

@RestController
class NovelReadingController {

    private final UserDirectoryService users;
    private final NovelResumeService resume;
    private final ChapterMarksService marks;
    private final ChapterListViewService views;

    NovelReadingController(UserDirectoryService users, NovelResumeService resume, ChapterMarksService marks,
            ChapterListViewService views) {
        this.users = users;
        this.resume = resume;
        this.marks = marks;
        this.views = views;
    }

    @GetMapping("/api/progress/novels/{novelId}/resume")
    NovelResumeResponse resume(@PathVariable long novelId, Authentication authentication) {
        return resume.resolve(users.requireIdByEmail(authentication.getName()), novelId);
    }

    @PutMapping("/api/reading/novels/{novelId}/chapters/read")
    List<Long> setReadMarks(@PathVariable long novelId, @Valid @RequestBody ChapterMarksRequest request,
            Authentication authentication) {
        return marks.read(users.requireIdByEmail(authentication.getName()), novelId, request);
    }

    @PutMapping("/api/reading/novels/{novelId}/chapters/bookmarks")
    List<Long> setBookmarks(@PathVariable long novelId, @Valid @RequestBody ChapterMarksRequest request,
            Authentication authentication) {
        return marks.bookmark(users.requireIdByEmail(authentication.getName()), novelId, request);
    }

    @GetMapping("/api/reading/novels/{novelId}/chapter-list")
    ChapterListViewResponse chapterList(@PathVariable long novelId, Authentication authentication) {
        return views.get(users.requireIdByEmail(authentication.getName()), novelId);
    }

    @PutMapping("/api/reading/novels/{novelId}/chapter-list")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setNovelView(@PathVariable long novelId, @RequestBody ChapterViewRequest request,
            Authentication authentication) {
        views.replace(users.requireIdByEmail(authentication.getName()), novelId, request);
    }

    @PutMapping("/api/reading/chapter-list/default")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setAccountView(@RequestBody ChapterViewRequest request, Authentication authentication) {
        views.replace(users.requireIdByEmail(authentication.getName()), null, request);
    }
}
