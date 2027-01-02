package com.yeo_li.yeol_post.domain.post.domain;

import com.yeo_li.yeol_post.domain.category.Category;
import com.yeo_li.yeol_post.domain.post_tag.PostTag;
import com.yeo_li.yeol_post.domain.user.domain.User;
import com.yeo_li.yeol_post.global.common.entity.BaseTimeEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class Post extends BaseTimeEntity {

    private static final int MAX_THUMBNAIL_URL_LENGTH = 500;
    private static final int MAX_THUMBNAIL_SIZE = 10_000;
    private static final Pattern THUMBNAIL_PATH = Pattern.compile("/api/v1/images/[A-Za-z0-9._-]+");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Lob
    @Column(columnDefinition = "MEDIUMTEXT", nullable = false)
    private String content;

    private String summary;

    @Column(length = MAX_THUMBNAIL_URL_LENGTH)
    @Setter(AccessLevel.NONE)
    private String thumbnailUrl;

    @Setter(AccessLevel.NONE)
    private Integer thumbnailWidth;

    @Setter(AccessLevel.NONE)
    private Integer thumbnailHeight;

    private Long views = 0L;

    // @Column(nullable = false)
    private String author;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private Boolean isPublished;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private Boolean isDeleted;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PostTag> postTags = new ArrayList<>();

    public void changeThumbnail(String url, Integer width, Integer height) {
        if (url == null) {
            return;
        }
        if (url.isBlank()) {
            thumbnailUrl = null;
            thumbnailWidth = null;
            thumbnailHeight = null;
            return;
        }
        if (!isValidThumbnailUrl(url)) {
            throw new IllegalArgumentException("썸네일 주소가 올바르지 않습니다.");
        }
        if (!isValidThumbnailSize(width) || !isValidThumbnailSize(height)) {
            throw new IllegalArgumentException("썸네일 크기가 올바르지 않습니다.");
        }

        thumbnailUrl = url;
        thumbnailWidth = width;
        thumbnailHeight = height;
    }

    private static boolean isValidThumbnailUrl(String url) {
        if (url.length() > MAX_THUMBNAIL_URL_LENGTH) {
            return false;
        }
        try {
            URI uri = URI.create(url);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                && uri.getHost() != null && uri.getRawUserInfo() == null
                && uri.getRawQuery() == null && uri.getRawFragment() == null
                && THUMBNAIL_PATH.matcher(uri.getRawPath()).matches()
                && uri.equals(uri.normalize());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean isValidThumbnailSize(Integer size) {
        return size != null && size >= 1 && size <= MAX_THUMBNAIL_SIZE;
    }

    public void increaseViewCount() {
        this.views++;
    }
}
