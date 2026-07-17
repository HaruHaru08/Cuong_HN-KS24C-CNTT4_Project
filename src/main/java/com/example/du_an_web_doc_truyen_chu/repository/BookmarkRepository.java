package com.example.du_an_web_doc_truyen_chu.repository;

import com.example.du_an_web_doc_truyen_chu.entity.Bookmark;
import com.example.du_an_web_doc_truyen_chu.entity.BookmarkId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookmarkRepository extends JpaRepository<Bookmark, BookmarkId> {
    List<Bookmark> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Bookmark> findByUserIdAndNovelId(Long userId, Long novelId);

    boolean existsByUserIdAndNovelId(Long userId, Long novelId);

    void deleteByUserIdAndNovelId(Long userId, Long novelId);

    List<Bookmark> findByNovelIdOrderByCreatedAtDesc(Long novelId);
}
