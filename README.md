# API Inteligente com Reconhecimento de Fala e Spring Boot

Projeto final do Bootcamp DIO "Itaú - Java com Inteligência Artificial": uma API de
orçamento financeira com **Spring Boot** e **Spring AI** que processa comandos de voz,
transcreve para texto, usa IA para entender a intenção, executa ferramentas reais
(registrar/consultar transações) e responde em áudio.

> Detalhes, fluxo, melhoria implementada (TTS em WAV), tecnologias e como testar:
> veja [`05-spring-ai/README.md`](05-spring-ai/README.md).

## Visão geral

- Entrada: áudio enviado pelo cliente (`POST /transactions/ai`).
- Processamento: transcrição (Speech-to-Text) → IA (ChatClient) → Tool Calling → resposta em voz (Text-to-Speech).
- Persistência: transações em banco (H2 em memória no ambiente local).
- Melhoria deste projeto: geração da resposta em voz em **WAV** (o runtime local Ollama
  não aceita MP3), com ajuste de voz e retorno `audio/wav`.

## Tecnologias

Java 25, Spring Boot 4.0.5, Spring AI 2.0.0-M4, Ollama (modelo `lfm3-audio`), H2, Spring Data JPA, Gradle.

## Como executar

1. Ter o Ollama ativo em `http://localhost:11434` com o modelo `lfm3-audio`.
2. Na pasta `05-spring-ai`: `.\gradlew.bat bootRun` (Windows).
3. Acessar `http://localhost:8080`.

## Teste rápido

```powershell
curl.exe -s -o resposta_ia.wav -w "HTTP=%{http_code} type=%{content_type}\n" `
  -X POST http://localhost:8080/transactions/ai `
  -F "file=@Caminho\para\audio.wav"
```

Esperado: `HTTP=200` e `type=audio/wav`. Confirme a transação com
`curl.exe -s http://localhost:8080/transactions/GROCERIES`.
