package com.yeo_li.yeol_post.domain.tag;

import com.yeo_li.yeol_post.global.common.response.code.resultCode.ErrorStatus;
import com.yeo_li.yeol_post.global.common.response.handler.TagHandler;
import com.yeo_li.yeol_post.domain.tag.dto.TagResponse;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagRepository tagRepository;

    public List<Tag> findOrCreateAll(List<String> tagNames) {
        if (tagNames == null) {
            return List.of();
        }
        List<Tag> result = new ArrayList<>();
        for (String name : tagNames) {
            Tag tag = tagRepository.findByTagName(name)
                .orElseGet(() -> tagRepository.save(new Tag(name)));
            result.add(tag);
        }

        return result;
    }

    public Tag findTagByTagName(String tagName) {
        return tagRepository.findByTagName(tagName)
            .orElseThrow(() -> new TagHandler(ErrorStatus.NOT_FOUND));
    }

    public Tag findTagById(int tagId) {
        return tagRepository.findTagById(tagId);
    }

    public List<TagResponse> getAllTags() {
        List<Tag> tags = tagRepository.findAll();

        List<TagResponse> tagResponses = new ArrayList<>();
        for (Tag tag : tags) {
            tagResponses.add(new TagResponse(tag.getId(), tag.getTagName()));
        }
        return tagResponses;
    }

}
