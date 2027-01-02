package com.yeo_li.yeol_post.domain.post.dto.response;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yeo_li.yeol_post.domain.post.domain.Post;
import java.util.List;
import org.junit.jupiter.api.Test;

class PostResponseTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
        .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    @Test
    void 썸네일이_없는_글도_세_필드를_null로_반환한다() {
        JsonNode response = objectMapper.valueToTree(PostResponse.from(new Post(), null, List.of()));

        assertThat(response.path("thumbnail_url").isNull()).isTrue();
        assertThat(response.path("thumbnail_width").isNull()).isTrue();
        assertThat(response.path("thumbnail_height").isNull()).isTrue();
    }

    @Test
    void 썸네일_주소와_픽셀을_snake_case로_반환한다() {
        Post post = new Post();
        String url = "https://api.yeo-li.com/api/v1/images/thumbnail.jpg";
        post.changeThumbnail(url, 2048, 1536);

        JsonNode response = objectMapper.valueToTree(PostResponse.from(post, null, List.of()));

        assertThat(response.path("thumbnail_url").asText()).isEqualTo(url);
        assertThat(response.path("thumbnail_width").asInt()).isEqualTo(2048);
        assertThat(response.path("thumbnail_height").asInt()).isEqualTo(1536);
    }
}
