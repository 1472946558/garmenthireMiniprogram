package com.garment.recruit.post;

import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/v1/posts")
public class PostController {
    private final PostFeedService feedService;
    public PostController(PostFeedService feedService) { this.feedService = feedService; }

    @GetMapping("/{id}")
    public ApiResponse<PostFeedService.PostSummary> detail(@PathVariable Long id, @RequestParam(required = false) Long userId) {
        PostFeedService.PostSummary post = feedService.findPublishedById(id, userId);
        if (post == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "信息不存在或已下架");
        return ApiResponse.ok(post);
    }

    @GetMapping
    public ApiResponse<PostFeedService.PostPage> list(
            @RequestParam(required = false) Long siteId,
            @RequestParam(required = false) Long subSiteId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String categoryCode,
            @RequestParam(required = false) Long filterOptionId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(feedService.search(siteId, subSiteId, categoryId, categoryCode, filterOptionId, keyword, userId, page, pageSize));
    }
}
