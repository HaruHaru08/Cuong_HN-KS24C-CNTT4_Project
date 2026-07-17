package com.example.du_an_web_doc_truyen_chu.repository;

import com.example.du_an_web_doc_truyen_chu.entity.ReadingHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReadingHistoryRepository extends JpaRepository<ReadingHistory, Long> {
    List<ReadingHistory> findByUserIdOrderByUpdatedAtDesc(Long userId);
    Optional<ReadingHistory> findByUserIdAndNovelId(Long userId, Long novelId);
}
