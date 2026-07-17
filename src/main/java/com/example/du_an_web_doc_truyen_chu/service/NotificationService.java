package com.example.du_an_web_doc_truyen_chu.service;

import com.example.du_an_web_doc_truyen_chu.entity.*;
import com.example.du_an_web_doc_truyen_chu.repository.BookmarkRepository;
import com.example.du_an_web_doc_truyen_chu.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final BookmarkRepository bookmarkRepository;

    @Transactional
    public void markAsRead(Long userId, Long notificationId) {
        notificationRepository.markAsRead(notificationId, userId);
        notificationRepository.flush();
        log.info("Notification marked as read: userId={}, notificationId={}", userId, notificationId);
    }

    @Transactional
    public void markAllAsRead(Long userId) {
        notificationRepository.markAllAsRead(userId);
        notificationRepository.flush();
        log.info("All notifications marked as read for userId={}", userId);
    }

    @Transactional(readOnly = true)
    public long countUnread(Long userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    @Transactional
    public void notifyChapterPublished(User author, Novel novel, Chapter chapter) {
        if (author == null) return;
        Notification notification = Notification.builder()
                .type(Notification.NotificationType.STORY_UPDATE)
                .title("Chapter Published")
                .message("Chapter " + chapter.getChapterNumber() + " of \"" + novel.getTitle() + "\" has been published.")
                .isRead(false)
                .redirectUrl("/reader?chapterId=" + chapter.getId() + "&novelId=" + novel.getId())
                .user(author)
                .build();
        notificationRepository.save(notification);
        log.info("Notification created: chapter published for author={}, novel={}", author.getUsername(), novel.getTitle());
    }

    @Transactional
    public void notifyCommentPosted(User novelAuthor, Novel novel, User commenter) {
        if (novelAuthor == null || novelAuthor.getId().equals(commenter.getId())) return;
        Notification notification = Notification.builder()
                .type(Notification.NotificationType.COMMENT_REPLY)
                .title("New Comment")
                .message(commenter.getUsername() + " commented on \"" + novel.getTitle() + "\".")
                .isRead(false)
                .redirectUrl("/novel/" + novel.getId())
                .user(novelAuthor)
                .build();
        notificationRepository.save(notification);
        log.info("Notification created: comment posted on novel={} by {}", novel.getTitle(), commenter.getUsername());
    }

    @Transactional
    public void notifyReplyPosted(User parentCommentAuthor, Novel novel, User replier) {
        if (parentCommentAuthor == null || parentCommentAuthor.getId().equals(replier.getId())) return;
        Notification notification = Notification.builder()
                .type(Notification.NotificationType.COMMENT_REPLY)
                .title("New Reply")
                .message(replier.getUsername() + " replied to your comment on \"" + novel.getTitle() + "\".")
                .isRead(false)
                .redirectUrl("/novel/" + novel.getId())
                .user(parentCommentAuthor)
                .build();
        notificationRepository.save(notification);
        log.info("Notification created: reply on novel={} by {}", novel.getTitle(), replier.getUsername());
    }

    @Transactional
    public void notifyApprovalStatus(User author, Novel novel, boolean approved) {
        if (author == null) return;
        String title = approved ? "Novel Approved" : "Novel Rejected";
        String message = approved
                ? "Your novel \"" + novel.getTitle() + "\" has been approved and is now live!"
                : "Your novel \"" + novel.getTitle() + "\" has been rejected. Please review the feedback.";
        Notification notification = Notification.builder()
                .type(Notification.NotificationType.APPROVAL_STATUS)
                .title(title)
                .message(message)
                .isRead(false)
                .redirectUrl("/novel/" + novel.getId())
                .user(author)
                .build();
        notificationRepository.save(notification);
        log.info("Notification created: approval status for author={}, novel={}, approved={}", author.getUsername(), novel.getTitle(), approved);
    }

    @Transactional
    public void notifyBookmarkers(User publisher, Novel novel, Chapter chapter) {
        List<Bookmark> bookmarks = bookmarkRepository.findByNovelIdOrderByCreatedAtDesc(novel.getId());
        for (Bookmark bookmark : bookmarks) {
            User bookmarker = bookmark.getUser();
            if (bookmarker == null || bookmarker.getId().equals(publisher.getId())) continue;
            Notification notification = Notification.builder()
                    .type(Notification.NotificationType.STORY_UPDATE)
                    .title("New Chapter")
                    .message("Chapter " + chapter.getChapterNumber() + " of \"" + novel.getTitle() + "\" has been published.")
                    .isRead(false)
                    .redirectUrl("/reader?chapterId=" + chapter.getId() + "&novelId=" + novel.getId())
                    .user(bookmarker)
                    .build();
            notificationRepository.save(notification);
            log.info("Notification created: chapter update for bookmarker={}, novel={}", bookmarker.getUsername(), novel.getTitle());
        }
    }

    @Transactional
    public void notifyReportStatus(User reporter, AbuseReport report, boolean resolved) {
        if (reporter == null) return;
        String title = resolved ? "Report Resolved" : "Report Dismissed";
        String message = resolved
                ? "Your report #" + report.getId() + " has been resolved. The content has been reviewed and action has been taken."
                : "Your report #" + report.getId() + " has been dismissed. The content was found to not violate our guidelines.";
        Notification notification = Notification.builder()
                .type(Notification.NotificationType.REPORT_STATUS)
                .title(title)
                .message(message)
                .isRead(false)
                .redirectUrl("/notifications")
                .user(reporter)
                .build();
        notificationRepository.save(notification);
        log.info("Notification created: report status for reporter={}, reportId={}, resolved={}", reporter.getUsername(), report.getId(), resolved);
    }
}
