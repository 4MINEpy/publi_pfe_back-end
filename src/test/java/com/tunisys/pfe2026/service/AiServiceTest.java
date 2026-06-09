package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.langchain4j.model.openai.OpenAiChatModel;

@ExtendWith(MockitoExtension.class)
public class AiServiceTest {

    @Mock
    private OpenAiChatModel chatModel;

    @InjectMocks
    private AiService aiService;

    @Test
    void ask_shouldDelegateToModel() {
        String prompt = "What is a feasibility study?";
        String expected = "A feasibility study is an analysis...";

        when(chatModel.chat(prompt)).thenReturn(expected);

        String result = aiService.ask(prompt);

        assertEquals(expected, result);
        verify(chatModel).chat(prompt);
    }

    @Test
    void ask_withEmptyPrompt_shouldStillCallModel() {
        when(chatModel.chat("")).thenReturn("");

        String result = aiService.ask("");

        assertEquals("", result);
        verify(chatModel).chat("");
    }

    @Test
    void ask_modelThrows_shouldPropagate() {
        when(chatModel.chat(anyString()))
                .thenThrow(new RuntimeException("API error"));

        assertThrows(RuntimeException.class,
                () -> aiService.ask("test"));
    }
}
