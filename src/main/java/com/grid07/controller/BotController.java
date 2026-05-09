package com.grid07.controller;

import com.grid07.dto.request.CreateBotRequest;
import com.grid07.dto.response.ApiResponse;
import com.grid07.dto.response.BotResponse;
import com.grid07.service.BotService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bots")
@RequiredArgsConstructor
@Tag(name = "Bots", description = "Bot management")
public class BotController {

    private final BotService botService;

    @Operation(summary = "Register a new bot")
    @PostMapping
    public ResponseEntity<ApiResponse<BotResponse>> createBot(@Valid @RequestBody CreateBotRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Bot created.", botService.createBot(req)));
    }

    @Operation(summary = "Get bot by ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BotResponse>> getBot(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(botService.getBot(id)));
    }
}
