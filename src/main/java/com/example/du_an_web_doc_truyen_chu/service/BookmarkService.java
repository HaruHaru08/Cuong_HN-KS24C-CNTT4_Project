package com.example.du_an_web_doc_truyen_chu.service;

import com.example.du_an_web_doc_truyen_chu.entity.Bookmark;
import com.example.du_an_web_doc_truyen_chu.entity.BookmarkId;
import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.entity.User;
import com.example.du_an_web_doc_truyen_chu.repository.BookmarkRepository;
import com.example.du_an_web_doc_truyen_chu.repository.NovelRepository;
import com.example.du_an_web_doc_truyen_chu.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookmarkService {

    private final BookmarkRepository bookmarkRepository;
    private final NovelRepository novelRepository;
    private final UserRepository userRepository;

    @Transactional
    public Map<String, Object> toggleBookmark(Long userId, Long novelId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Novel novel = novelRepository.findById(novelId)
                .orElseThrow(() -> new IllegalArgumentException("Novel not found"));

        boolean exists = bookmarkRepository.existsByUserIdAndNovelId(userId, novelId);

        if (exists) {
            bookmarkRepository.deleteByUserIdAndNovelId(userId, novelId);
            log.info("Bookmark removed: userId={}, novelId={}", userId, novelId);
            return Map.of("bookmarked", false, "message", "Bookmark removed");
        } else {
            Bookmark bookmark = Bookmark.builder()
                    .id(new BookmarkId(userId, novelId))
                    .user(user)
                    .novel(novel)
                    .build();
            bookmarkRepository.save(bookmark);
            log.info("Bookmark added: userId={}, novelId={}", userId, novelId);
            return Map.of("bookmarked", true, "message", "Bookmark added");
        }
    }

    @Transactional(readOnly = true)
    public boolean isBookmarked(Long userId, Long novelId) {
        return bookmarkRepository.existsByUserIdAndNovelId(userId, novelId);
    }
}
