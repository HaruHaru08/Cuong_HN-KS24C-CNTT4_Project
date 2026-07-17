package com.example.du_an_web_doc_truyen_chu.entity;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
@EqualsAndHashCode
public class NovelDTO {
    private Long id;
    private String title;
    private String author;
    private String coverUrl;
    private String description;
    private List<String> tags;
    private String status;
    private String latestChapter;
    private long viewCount;
    private double rating;
    private boolean featured;
    private String category;
}
