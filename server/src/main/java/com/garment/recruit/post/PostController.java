package com.garment.recruit.post;

import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/posts")
public class PostController {
    private final PostFeedService feedService;
    public PostController(PostFeedService feedService) { this.feedService = feedService; }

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
