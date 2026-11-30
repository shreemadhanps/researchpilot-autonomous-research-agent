package com.shreemadhan.researchassistant.service;

import com.shreemadhan.researchassistant.dto.Dtos.SettingsDto;
import com.shreemadhan.researchassistant.dto.Dtos.SettingsRequest;
import com.shreemadhan.researchassistant.entity.User;
import com.shreemadhan.researchassistant.entity.UserSettings;
import com.shreemadhan.researchassistant.integration.GeminiClient;
import com.shreemadhan.researchassistant.repository.UserRepository;
import com.shreemadhan.researchassistant.repository.UserSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profile + preferences. This is a single-user app, so there is exactly one user row. */
@Service
public class SettingsService {

    private final UserRepository userRepository;
    private final UserSettingsRepository settingsRepository;
    private final GeminiClient geminiClient;

    public SettingsService(UserRepository userRepository, UserSettingsRepository settingsRepository,
                           GeminiClient geminiClient) {
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
        this.geminiClient = geminiClient;
    }

    @Transactional
    public User currentUser() {
        return userRepository.findFirstByOrderByIdAsc().orElseGet(() -> {
            User u = new User();
            u.setFullName("Researcher");
            return userRepository.save(u);
        });
    }

    @Transactional
    public UserSettings currentSettings() {
        User user = currentUser();
        return settingsRepository.findByUserId(user.getId()).orElseGet(() -> {
            UserSettings s = new UserSettings();
            s.setUser(user);
            s.setResearchInterests("");
            s.setPreferredTopics("");
            return settingsRepository.save(s);
        });
    }

    public SettingsDto get() {
        UserSettings s = currentSettings();
        User u = s.getUser();
        return new SettingsDto(u.getFullName(), u.getEmail(), u.getInstitution(), s.getResearchInterests(),
                s.getPreferredTopics(), s.isNotificationsEnabled(), s.getReminderHoursBefore(), s.isAiEnabled(),
                s.getAiModel(), s.getMaxPapersPerRun(), s.isWeeklyReportEnabled(), geminiClient.isConfigured(),
                effectiveModel(), geminiClient.isConfigured() ? geminiClient.maskedKey() : "");
    }

    @Transactional
    public SettingsDto update(SettingsRequest req) {
        UserSettings s = currentSettings();
        User u = s.getUser();
        u.setFullName(req.fullName().trim());
        u.setEmail(req.email());
        u.setInstitution(req.institution());
        userRepository.save(u);

        s.setResearchInterests(req.researchInterests());
        s.setPreferredTopics(req.preferredTopics());
        if (req.notificationsEnabled() != null) s.setNotificationsEnabled(req.notificationsEnabled());
        if (req.reminderHoursBefore() != null) s.setReminderHoursBefore(req.reminderHoursBefore());
        if (req.aiEnabled() != null) s.setAiEnabled(req.aiEnabled());
        s.setAiModel(req.aiModel() == null || req.aiModel().isBlank() ? null : req.aiModel().trim());
        if (req.maxPapersPerRun() != null) s.setMaxPapersPerRun(req.maxPapersPerRun());
        if (req.weeklyReportEnabled() != null) s.setWeeklyReportEnabled(req.weeklyReportEnabled());
        settingsRepository.save(s);
        return get();
    }

    /** The Gemini model that will actually be used (settings override > application.properties). */
    public String effectiveModel() {
        UserSettings s = currentSettings();
        return s.getAiModel() == null || s.getAiModel().isBlank() ? geminiClient.getDefaultModel() : s.getAiModel();
    }

    /** True when the agent will use Gemini (key present AND AI enabled in settings). */
    public boolean geminiActive() {
        return geminiClient.isConfigured() && currentSettings().isAiEnabled();
    }
}
