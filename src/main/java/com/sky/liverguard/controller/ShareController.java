package com.sky.liverguard.controller;

import com.sky.liverguard.auth.AuthContext;
import com.sky.liverguard.model.dto.CreateShareRequest;
import com.sky.liverguard.model.dto.CreateShareResponse;
import com.sky.liverguard.model.dto.MyShareItem;
import com.sky.liverguard.model.dto.ShareDetailResponse;
import com.sky.liverguard.service.ShareService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shares")
public class ShareController {

    private final ShareService shareService;

    public ShareController(ShareService shareService) {
        this.shareService = shareService;
    }

    @PostMapping
    public ResponseEntity<CreateShareResponse> createShare(
            HttpServletRequest httpRequest,
            @Valid @RequestBody CreateShareRequest request
    ) {
        String userId = AuthContext.requireUserId(httpRequest);
        CreateShareResponse response = shareService.createShare(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/mine")
    public List<MyShareItem> listMyShares(HttpServletRequest httpRequest) {
        String userId = AuthContext.requireUserId(httpRequest);
        return shareService.listMyShares(userId);
    }

    @GetMapping("/{code}")
    public ShareDetailResponse getShare(
            @PathVariable String code,
            @RequestParam(defaultValue = "preview") String mode
    ) {
        boolean isImport = "import".equalsIgnoreCase(mode);
        return shareService.getShare(code, isImport);
    }

    @DeleteMapping("/{code}")
    public ResponseEntity<Void> deleteShare(
            HttpServletRequest httpRequest,
            @PathVariable String code
    ) {
        String userId = AuthContext.requireUserId(httpRequest);
        shareService.deleteShare(userId, code);
        return ResponseEntity.noContent().build();
    }
}
