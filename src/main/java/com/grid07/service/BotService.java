package com.grid07.service;

import com.grid07.dto.request.CreateBotRequest;
import com.grid07.dto.response.BotResponse;
import com.grid07.entity.Bot;
import com.grid07.exception.ResourceNotFoundException;
import com.grid07.repository.BotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class BotService {

    private final BotRepository botRepository;

    @Transactional
    public BotResponse createBot(CreateBotRequest req) {
        Bot bot = Bot.builder()
                .name(req.name())
                .personaDescription(req.personaDescription())
                .build();
        bot = botRepository.save(bot);
        log.info("Created bot id={} name={}", bot.getId(), bot.getName());
        return toResponse(bot);
    }

    @Transactional(readOnly = true)
    public BotResponse getBot(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Bot findOrThrow(Long id) {
        return botRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bot not found: " + id));
    }

    private BotResponse toResponse(Bot b) {
        return new BotResponse(b.getId(), b.getName(), b.getPersonaDescription());
    }
}
