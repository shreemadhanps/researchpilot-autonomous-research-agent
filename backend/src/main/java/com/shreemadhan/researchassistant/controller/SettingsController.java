package com.shreemadhan.researchassistant.controller;

import com.shreemadhan.researchassistant.dto.Dtos.SettingsDto;
import com.shreemadhan.researchassistant.dto.Dtos.SettingsRequest;
import com.shreemadhan.researchassistant.service.SettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * Settings API. The Gemini key is NOT editable here on purpose: it lives only in .env,
 * and the API only ever returns a masked preview (e.g. "****abcd").
 */
@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final SettingsService settingsService;

    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public SettingsDto get() {
        return settingsService.get();
    }

    @PutMapping
    public SettingsDto update(@Valid @RequestBody SettingsRequest req) {
        return settingsService.update(req);
    }
}
