package com.sky.liverguard.controller;

import com.sky.liverguard.auth.AuthContext;
import com.sky.liverguard.model.dto.HubScriptDetailResponse;
import com.sky.liverguard.model.dto.HubScriptListResponse;
import com.sky.liverguard.model.dto.HubScriptSummary;
import com.sky.liverguard.model.dto.HubVersionCheckRequest;
import com.sky.liverguard.model.dto.HubVersionCheckResponse;
import com.sky.liverguard.model.dto.PublishHubScriptRequest;
import com.sky.liverguard.service.HubService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/hub")
public class HubController {

    private final HubService hubService;

    public HubController(HubService hubService) {
        this.hubService = hubService;
    }

    @GetMapping("/scripts")
    public HubScriptListResponse listScripts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "updated") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return hubService.listScripts(q, tag, sort, page, pageSize);
    }

    @GetMapping("/scripts/{id}")
    public HubScriptDetailResponse getDetail(
            @PathVariable String id,
            @RequestParam(defaultValue = "preview") String mode
    ) {
        boolean isImport = "import".equalsIgnoreCase(mode);
        return hubService.getDetail(id, isImport);
    }

    @PostMapping("/versions/check")
    public HubVersionCheckResponse checkVersions(@Valid @RequestBody HubVersionCheckRequest request) {
        return hubService.checkVersions(request.ids());
    }

    @GetMapping("/mine")
    public List<HubScriptSummary> listMine(HttpServletRequest httpRequest) {
        String userId = AuthContext.requireUserId(httpRequest);
        return hubService.listMyScripts(userId);
    }

    @PostMapping("/scripts")
    public ResponseEntity<HubScriptSummary> publish(
            HttpServletRequest httpRequest,
            @Valid @RequestBody PublishHubScriptRequest request
    ) {
        String userId = AuthContext.requireUserId(httpRequest);
        HubScriptSummary created = hubService.publish(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/scripts/{id}")
    public HubScriptSummary publishNewVersion(
            HttpServletRequest httpRequest,
            @PathVariable String id,
            @Valid @RequestBody PublishHubScriptRequest request
    ) {
        String userId = AuthContext.requireUserId(httpRequest);
        return hubService.publishNewVersion(userId, id, request);
    }

    @DeleteMapping("/scripts/{id}")
    public ResponseEntity<Void> deleteScript(
            HttpServletRequest httpRequest,
            @PathVariable String id
    ) {
        String userId = AuthContext.requireUserId(httpRequest);
        hubService.deleteScript(userId, id);
        return ResponseEntity.noContent().build();
    }
}
