package com.example.du_an_web_doc_truyen_chu.service;

import com.example.du_an_web_doc_truyen_chu.entity.Comment;
import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.entity.User;
import com.example.du_an_web_doc_truyen_chu.repository.CommentRepository;
import com.example.du_an_web_doc_truyen_chu.repository.NovelRepository;
import com.example.du_an_web_doc_truyen_chu.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommentService {

    private final CommentRepository commentRepository;
    private final NovelRepository novelRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Transactional
    public Comment addComment(Long userId, Long novelId, String content, Integer ratingStars) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Novel novel = novelRepository.findById(novelId)
                .orElseThrow(() -> new IllegalArgumentException("Novel not found"));

        Comment comment = Comment.builder()
                .content(content.trim())
                .ratingStars(ratingStars != null ? Math.max(1, Math.min(5, ratingStars)) : null)
                .status(Comment.CommentStatus.APPROVED)
                .user(user)
                .novel(novel)
                .build();

        Comment saved = commentRepository.save(comment);
        log.info("Comment added: userId={}, novelId={}, rating={}", userId, novelId, ratingStars);

        if (novel.getAuthor() != null) {
            notificationService.notifyCommentPosted(novel.getAuthor(), novel, user);
        }

        return saved;
    }

    @Transactional
    public Comment addReply(Long userId, Long novelId, Long parentCommentId, String content) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Novel novel = novelRepository.findById(novelId)
                .orElseThrow(() -> new IllegalArgumentException("Novel not found"));
        Comment parent = commentRepository.findById(parentCommentId)
                .orElseThrow(() -> new IllegalArgumentException("Parent comment not found"));

        Comment reply = Comment.builder()
                .content(content.trim())
                .status(Comment.CommentStatus.APPROVED)
                .user(user)
                .novel(novel)
                .parent(parent)
                .build();

        Comment saved = commentRepository.save(reply);
        log.info("Reply added: userId={}, novelId={}, parentId={}", userId, novelId, parentCommentId);

        if (parent.getUser() != null) {
            notificationService.notifyReplyPosted(parent.getUser(), novel, user);
        }

        return saved;
    }
}
