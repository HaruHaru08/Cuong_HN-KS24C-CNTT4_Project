package com.example.du_an_web_doc_truyen_chu.repository;

import com.example.du_an_web_doc_truyen_chu.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByNovelIdAndStatusOrderByCreatedAtDesc(Long novelId, Comment.CommentStatus status);

    List<Comment> findByNovelIdAndParentIsNullAndStatusOrderByCreatedAtDesc(Long novelId, Comment.CommentStatus status);
}
