package com.garment.recruit.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.garment.recruit.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/wechat")
public class WechatMediaCheckController {
    private final PostSecurityService securityService;
    private final WechatContentSecurityClient client;
    private final String msgToken;

    public WechatMediaCheckController(PostSecurityService securityService,
                                      WechatContentSecurityClient client,
                                      @Value("${app.wechat.msg-token:}") String msgToken) {
        this.securityService = securityService;
        this.client = client;
        this.msgToken = msgToken == null ? "" : msgToken.trim();
    }

    @GetMapping(value = "/media-check-callback", produces = MediaType.TEXT_PLAIN_VALUE)
    public String verify(@RequestParam(required = false) String signature,
                         @RequestParam(required = false) String timestamp,
                         @RequestParam(required = false) String nonce,
                         @RequestParam(required = false) String echostr) {
        if (!client.verifyCallbackSignature(msgToken, signature, timestamp, nonce)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "invalid signature");
        }
        return echostr == null ? "" : echostr;
    }

    @PostMapping("/media-check-callback")
    public ApiResponse<Void> callback(@RequestBody JsonNode body,
                                      @RequestParam Map<String, String> params) {
        if (!client.verifyCallbackSignature(msgToken, params.get("signature"), params.get("timestamp"), params.get("nonce"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "invalid signature");
        }
        String traceId = body.path("trace_id").asText(null);
        JsonNode result = body.path("result");
        String suggest = result.path("suggest").asText(null);
        String label = result.path("label").asText(null);
        securityService.handleCallback(traceId, suggest, label, body.path("detail").toString());
        return ApiResponse.ok(null);
    }
}
