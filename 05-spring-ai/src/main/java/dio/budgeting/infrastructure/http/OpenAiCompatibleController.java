package dio.budgeting.infrastructure.http;

import dio.budgeting.application.ListTransactionsByCategoryUseCase;
import dio.budgeting.application.PersistTransactionUseCase;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1")
public class OpenAiCompatibleController {

    private static final String MODEL_ID = "budgeting-assistant";
    private final ChatClient chatClient;

    public OpenAiCompatibleController(PersistTransactionUseCase persistTransactionUseCase,
                                      ListTransactionsByCategoryUseCase listTransactionsByCategoryUseCase,
                                      @Value("classpath:prompts/system-message.st") Resource systemPrompt,
                                      ChatClient.Builder chatClientBuilder) throws IOException {
        this.chatClient = chatClientBuilder
                .defaultSystem(systemPrompt.getContentAsString(StandardCharsets.UTF_8))
                .defaultTools(persistTransactionUseCase, listTransactionsByCategoryUseCase)
                .build();
    }

    @GetMapping("/models")
    public ModelsResponse listModels() {
        return new ModelsResponse("list", List.of(new ModelInfo(MODEL_ID, "model", "dio-budgeting")));
    }

    @PostMapping("/chat/completions")
    public ChatCompletionResponse chatCompletions(@RequestBody ChatCompletionRequest request) {
        String userMessage = request.messages().stream()
                .filter(m -> "user".equalsIgnoreCase(m.role()))
                .reduce((first, second) -> second)
                .map(Message::content)
                .orElse("");

        String reply = chatClient.prompt().user(userMessage).call().content();

        return new ChatCompletionResponse(
                "chatcmpl-" + UUID.randomUUID(),
                "chat.completion",
                Instant.now().getEpochSecond(),
                MODEL_ID,
                List.of(new Choice(0, new Message("assistant", reply), "stop"))
        );
    }

    public record ModelsResponse(String object, List<ModelInfo> data) {}
    public record ModelInfo(String id, String object, String owned_by) {}
    public record ChatCompletionRequest(String model, List<Message> messages) {}
    public record Message(String role, String content) {}
    public record ChatCompletionResponse(String id, String object, long created, String model, List<Choice> choices) {}
    public record Choice(int index, Message message, String finish_reason) {}
}
