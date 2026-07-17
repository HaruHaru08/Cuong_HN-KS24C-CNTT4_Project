package com.example.du_an_web_doc_truyen_chu.service;

import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.repository.ViewStatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ViewStatService {

    private final ViewStatRepository viewStatRepository;

    @Transactional
    public void recordView(Novel novel) {
        LocalDate today = LocalDate.now();
        viewStatRepository.incrementViewCount(novel.getId(), today);
    }

    public long getTodayViews() {
        return viewStatRepository.sumViewCountByDate(LocalDate.now());
    }

    public long getThisMonthViews() {
        LocalDate now = LocalDate.now();
        LocalDate startOfMonth = now.withDayOfMonth(1);
        return viewStatRepository.sumViewCountBetween(startOfMonth, now);
    }

    public long getLastMonthViews() {
        LocalDate now = LocalDate.now();
        LocalDate startOfLastMonth = now.minusMonths(1).withDayOfMonth(1);
        LocalDate endOfLastMonth = now.withDayOfMonth(1).minusDays(1);
        return viewStatRepository.sumViewCountBetween(startOfLastMonth, endOfLastMonth);
    }

    public List<Long> getMonthlyViewsLast12Months() {
        List<Long> monthlyViews = new ArrayList<>();
        LocalDate now = LocalDate.now();

        for (int i = 11; i >= 0; i--) {
            LocalDate month = now.minusMonths(i);
            LocalDate startOfMonth = month.withDayOfMonth(1);
            LocalDate endOfMonth = month.withDayOfMonth(month.lengthOfMonth());
            long views = viewStatRepository.sumViewCountBetween(startOfMonth, endOfMonth);
            monthlyViews.add(views);
        }

        return monthlyViews;
    }

    public double getViewsTrend() {
        long thisMonth = getThisMonthViews();
        long lastMonth = getLastMonthViews();
        if (lastMonth == 0) return thisMonth > 0 ? 100.0 : 0.0;
        return Math.round(((thisMonth - lastMonth) * 100.0 / lastMonth) * 10.0) / 10.0;
    }
}
