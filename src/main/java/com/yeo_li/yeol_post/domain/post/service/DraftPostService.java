package com.yeo_li.yeol_post.domain.post.service;

import com.yeo_li.yeol_post.domain.category.Category;
import com.yeo_li.yeol_post.domain.category.CategoryService;
import com.yeo_li.yeol_post.domain.post.command.DraftPostCreateCommand;
import com.yeo_li.yeol_post.domain.post.domain.Post;
import com.yeo_li.yeol_post.domain.post.dto.PostCommandFactory;
import com.yeo_li.yeol_post.domain.post.dto.request.PostUpdateRequest;
import com.yeo_li.yeol_post.domain.post.event.PostPublishedEvent;
import com.yeo_li.yeol_post.domain.post.repository.PostRepository;
import com.yeo_li.yeol_post.domain.post_tag.PostTag;
import com.yeo_li.yeol_post.domain.post_tag.PostTagService;
import com.yeo_li.yeol_post.domain.streak.service.StreakService;
import com.yeo_li.yeol_post.domain.subscription.service.NewsLetterService;
import com.yeo_li.yeol_post.domain.subscription.service.SubscriptionService;
import com.yeo_li.yeol_post.domain.tag.Tag;
import com.yeo_li.yeol_post.domain.tag.TagService;
import com.yeo_li.yeol_post.global.logging.StructuredLog;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DraftPostService {

    private final TagService tagService;
    private final PostRepository postRepository;
    private final PostTagService postTagService;
    private final CategoryService categoryService;
    private final StreakService streakService;
    private final NewsLetterService newsLetterService;
    private final SubscriptionService subscriptionService;
    private final PostCommandFactory postCommandFactory;

    private final ApplicationEventPublisher publisher;

    @Transactional
    public Long createDraftPost(DraftPostCreateCommand command) {
        Post post = command.toEntity();
        List<Tag> tags = tagService.findOrCreateAll(command.tags());

        post = postRepository.save(post);

        postTagService.createPostTag(post, tags);

        log.info(StructuredLog.event(
                "DRAFT_POST_CREATED",
                "임시 게시물이 생성되었습니다.",
                "CREATED"
            )
            .field("postId", post.getId())
            .field("userId", post.getUser().getId())
            .field("categoryId", post.getCategory().getId())
            .field("tagCount", tags.size())
            .build());

        return post.getId();
    }

    @Transactional
    public void updateDraftPost(Long postId, PostUpdateRequest request) {
        Post post = postRepository.findPostById(postId);
        post.changeThumbnail(request.thumbnailUrl(), request.thumbnailWidth(), request.thumbnailHeight());

        if (request.title() != null) {
            post.setTitle(request.title());
        }
        if (request.summary() != null) {
            post.setSummary(request.summary());
        }
        if (request.content() != null) {
            post.setContent(request.content());
        }
        if (request.author() != null) {
            post.setAuthor(request.author());
        }
        if (request.categoryId() != null) {
            Category category = categoryService.findCategoryByCategoryId(request.categoryId());
            post.setCategory(category);
        }

        Integer tagCount = null;
        if (request.tags() != null) {
            List<Tag> tags = tagService.findOrCreateAll(request.tags());
            for (PostTag postTag : postTagService.findPostTagByPostId(postId)) {
                postTagService.deletePostTag(postTag.getId());
            }
            postTagService.createPostTag(post, tags);
            tagCount = tags.size();
        }

        log.info(StructuredLog.event(
                "DRAFT_POST_UPDATED",
                "임시 게시물이 수정되었습니다.",
                "UPDATED"
            )
            .field("postId", post.getId())
            .field("userId", post.getUser().getId())
            .field("categoryId", post.getCategory().getId())
            .field("tagCount", tagCount)
            .build());
    }

    @Transactional
    public void publishPost(Long postId) {
        Post post = postRepository.findPostById(postId);

        post.setIsPublished(true);
        post.setPublishedAt(LocalDateTime.now());

        publisher.publishEvent(
            new PostPublishedEvent(post.getId(), post.getTitle(), post.getSummary(),
                post.getPublishedAt())
        );

        log.info(StructuredLog.event(
                "DRAFT_POST_PUBLISHED",
                "임시 게시물이 발행 상태로 전환되었습니다.",
                "PUBLISHED"
            )
            .field("postId", post.getId())
            .field("userId", post.getUser().getId())
            .field("categoryId", post.getCategory().getId())
            .field("isPublished", post.getIsPublished())
            .build());
    }
}
