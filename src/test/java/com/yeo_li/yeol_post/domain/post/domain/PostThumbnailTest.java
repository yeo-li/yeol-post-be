package com.yeo_li.yeol_post.domain.post.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PostThumbnailTest {

    private static final String IMAGE_PREFIX = "https://api.yeo-li.com/api/v1/images/";
    private static final String THUMBNAIL_URL = IMAGE_PREFIX + "thumbnail.jpg";

    @Test
    void 썸네일은_세_항목을_함께_저장하고_생략하면_유지하며_빈_주소로_지운다() {
        Post post = new Post();

        post.changeThumbnail(THUMBNAIL_URL, 2048, 1536);
        post.changeThumbnail(null, null, 0);

        assertThat(post).extracting(Post::getThumbnailUrl, Post::getThumbnailWidth, Post::getThumbnailHeight)
            .containsExactly(THUMBNAIL_URL, 2048, 1536);

        post.changeThumbnail("", -1, null);

        assertThat(post).extracting(Post::getThumbnailUrl, Post::getThumbnailWidth, Post::getThumbnailHeight)
            .containsExactly(null, null, null);
    }

    @Test
    void 최대_주소_길이와_픽셀_범위의_양끝을_허용한다() {
        String url = IMAGE_PREFIX + "a".repeat(500 - IMAGE_PREFIX.length());
        Post post = new Post();

        post.changeThumbnail(url, 1, 10_000);

        assertThat(post).extracting(Post::getThumbnailUrl, Post::getThumbnailWidth, Post::getThumbnailHeight)
            .containsExactly(url, 1, 10_000);
    }

    @ParameterizedTest
    @MethodSource("invalidThumbnails")
    void 잘못된_썸네일은_기존_값을_바꾸지_않는다(String url, Integer width, Integer height) {
        Post post = new Post();
        post.changeThumbnail(THUMBNAIL_URL, 2048, 1536);

        assertThatIllegalArgumentException().isThrownBy(() -> post.changeThumbnail(url, width, height));

        assertThat(post).extracting(Post::getThumbnailUrl, Post::getThumbnailWidth, Post::getThumbnailHeight)
            .containsExactly(THUMBNAIL_URL, 2048, 1536);
    }

    private static Stream<Arguments> invalidThumbnails() {
        return Stream.of(
            arguments("https://example.com/photo.jpg", 2048, 1536),
            arguments("ftp://api.yeo-li.com/api/v1/images/thumbnail.jpg", 2048, 1536),
            arguments(THUMBNAIL_URL + "?version=1", 2048, 1536),
            arguments(IMAGE_PREFIX + "a".repeat(501 - IMAGE_PREFIX.length()), 2048, 1536),
            arguments(THUMBNAIL_URL, null, 1536),
            arguments(THUMBNAIL_URL, 2048, null),
            arguments(THUMBNAIL_URL, 2048, 0),
            arguments(THUMBNAIL_URL, 10_001, 1536)
        );
    }
}
