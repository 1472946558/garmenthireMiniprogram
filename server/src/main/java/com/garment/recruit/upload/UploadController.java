package com.garment.recruit.upload;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/v1")
public class UploadController {
    private static final long IMAGE_MAX = 5L * 1024 * 1024;
    private static final long VIDEO_MAX = 100L * 1024 * 1024;
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> VIDEO_EXTENSIONS = Set.of("mp4", "mov");

    private final LocalFileStorage storage;

    public UploadController(LocalFileStorage storage) {
        this.storage = storage;
    }

    @PostMapping("/uploads")
    public ApiResponse<UploadResult> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "image") String mediaType) {
        AuthContext.requireUserId();
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("请选择要上传的文件");
        boolean video = "video".equalsIgnoreCase(mediaType);
        long max = video ? VIDEO_MAX : IMAGE_MAX;
        if (file.getSize() > max) {
            throw new IllegalArgumentException(video ? "视频不能超过 100MB" : "图片不能超过 5MB");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String extension = extension(original);
        Set<String> allowed = video ? VIDEO_EXTENSIONS : IMAGE_EXTENSIONS;
        if (!allowed.contains(extension)) {
            throw new IllegalArgumentException(video ? "只支持 MP4/MOV 视频" : "只支持 JPG/PNG/WebP 图片");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (video && !contentType.startsWith("video/")) throw new IllegalArgumentException("视频格式不正确");
        if (!video && !contentType.startsWith("image/")) throw new IllegalArgumentException("图片格式不正确");
        String url = storage.store(file, extension);
        return ApiResponse.ok(new UploadResult(url, video ? "video" : "image", file.getSize()));
    }

    private static String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record UploadResult(String url, String mediaType, long size) {}
}
