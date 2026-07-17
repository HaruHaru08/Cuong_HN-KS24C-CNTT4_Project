package com.example.du_an_web_doc_truyen_chu.repository;

import com.example.du_an_web_doc_truyen_chu.entity.ViewStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ViewStatRepository extends JpaRepository<ViewStat, Long> {

    Optional<ViewStat> findByNovelIdAndViewDate(Long novelId, LocalDate viewDate);

    @Modifying
    @Query(value = "INSERT INTO view_stats (novel_id, view_count, view_date) VALUES (:novelId, 1, :viewDate) ON DUPLICATE KEY UPDATE view_count = view_count + 1", nativeQuery = true)
    void incrementViewCount(@Param("novelId") Long novelId, @Param("viewDate") LocalDate viewDate);

    @Query("SELECT COALESCE(SUM(v.viewCount), 0) FROM ViewStat v WHERE v.viewDate = :date")
    long sumViewCountByDate(@Param("date") LocalDate date);

    @Query("SELECT COALESCE(SUM(v.viewCount), 0) FROM ViewStat v WHERE v.viewDate BETWEEN :startDate AND :endDate")
    long sumViewCountBetween(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    @Query("SELECT FUNCTION('MONTH', v.viewDate) as month, COALESCE(SUM(v.viewCount), 0) as total FROM ViewStat v WHERE FUNCTION('YEAR', v.viewDate) = :year GROUP BY FUNCTION('MONTH', v.viewDate) ORDER BY month")
    List<Object[]> sumViewCountGroupByMonth(@Param("year") int year);

    @Query("SELECT v.novel.id, COALESCE(SUM(v.viewCount), 0) FROM ViewStat v GROUP BY v.novel.id")
    List<Object[]> sumViewCountPerNovel();
}
