package com.example.du_an_web_doc_truyen_chu.entity;

import jakarta.persistence.Embeddable;
import lombok.*;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@ToString
public class BookmarkId implements Serializable {

    private Long userId;

    private Long novelId;
}
