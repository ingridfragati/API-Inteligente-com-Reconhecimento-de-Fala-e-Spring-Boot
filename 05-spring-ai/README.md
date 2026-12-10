# DIO Spring Boot — Projeto Final 05: Spring AI (API de Orçamento)

API inteligente de orçamento financeira com **Spring Boot** e **Spring AI**.
Recebe comandos de voz, transcreve para texto, usa IA para entender a intenção e
executar ferramentas reais (registrar/consultar transações) e devolve a resposta em áudio.

> Projeto do Bootcamp DIO "Itaú - Java com Inteligência Artificial".
> Este README documenta **esta** versão e a melhoria implementada — revise e ajuste com suas palavras.

---

## O que o projeto faz

Fluxo principal (o desafio pede esta cadeia):

1. **Receber** um arquivo de áudio enviado pelo cliente (`POST /transactions/ai`).
2. **Transcrever** o áudio em texto (Speech-to-Text).
3. **Usar IA** para entender a intenção (ex.: "gastei 35 reais no mercado").
4. **Executar uma função real** da aplicação (Tool Calling).
5. **Criar ou consultar** transações financeiras (persistência em banco).
6. **Gerar** a resposta final em voz (Text-to-Speech).

### Endpoints

| Método | Rota | O que faz |
|---|---|---|
| `POST` | `/transactions/ai` (multipart: `file`) | Áudio → texto → IA → tool → resposta em **WAV** |
| `POST` | `/transactions` (JSON) | Registra transação (`PersistTransactionUseCase`) |
| `GET` | `/transactions/{category}` | Lista transações por categoria |
| `GET` | `/v1/models` | Lista o modelo exposto (`budgeting-assistant`) |
| `POST` | `/v1/chat/completions` | API compatível com OpenAI (texto) com tool calling |

### Domínio e camadas

- **Categoria** (`Category`): ex. `GROCERIES`, `PHARMA`, `AUTO`.
- **Transaction** (`Transaction`): id, categoria, descrição, valor.
- **TransactionRepository**: contrato no domínio; implementação JPA em infraestrutura
  (padrão Repository + Clean Architecture).
- `application/` = use cases (persistir, listar) — reaproveitados pelo tool calling.
- `infrastructure/http/` = controllers; `infrastructure/persistence/` = adapters JPA.

### Ferramentas (Tool Calling) reais

O `ChatClient` recebe duas ferramentas reais (não simuladas):

- `persist-transaction` → `PersistTransactionUseCase` (grava no banco).
- `list-transactions-by-category` → `ListTransactionsByCategoryUseCase` (consulta).

Quando o modelo chama uma delas, o Spring AI executa de verdade e devolve o resultado
para a IA montar a resposta. A prova de que a ferramenta rodou é o **registro no banco**,
não a frase da resposta.

---

## Melhoria implementada

> Ajuste no **último estágio do fluxo** (Text-to-Speech), que estava quebrado com o runtime local.

**Problema:** gerar a resposta em voz retornava **HTTP 500**, com:

```
response_format "mp3" is not supported, use wav or pcm
```

**Causa:** o padrão usava **MP3**, mas o **Ollama** (runtime local) só aceita `wav` ou
`pcm` no endpoint de fala. Além disso, a voz `nova` não existia no Ollama (ele espera `female`/`male`).

**Correção:**

1. Em `TransactionController`, gerar a fala **explicitamente em WAV**:

```java
var speechOptions = TextToSpeechOptions.builder()
        .format("wav")
        .build();

TextToSpeechResponse speechResponse =
        textToSpeechModel.call(new TextToSpeechPrompt(result, speechOptions));
byte[] audio = speechResponse.getResult().getOutput();
```

2. O endpoint passou a retornar **`audio/wav`** (e `filename="audio.wav"`), em vez de `audio/mp3`.

3. Em `application.properties`, a voz foi ajustada para `female` (válida no Ollama).

**Resultado verificado:** `POST /transactions/ai` responde **HTTP 200** com um WAV válido,
e a transação é gravada no banco (confirmado lendo `/transactions/GROCERIES`).

> Alternativa (converter WAV→MP3 no app) exigiria ffmpeg e mais complexidade; não adotada,
> pois o desafio não exige MP3 especificamente.

---

## Tecnologias utilizadas

- **Java 25**
- **Spring Boot 4.0.5**
- **Spring AI 2.0.0-M4** (`ChatClient`, tool calling, transcrição, TTS)
- **Ollama** (runtime local) — modelo `lfm3-audio` (chat + transcrição + TTS)
- **H2** (banco em memória) e **Spring Data JPA**
- **Gradle**

Tudo roda **localmente**, sem chave de API paga.

---

## Como executar

Pré-requisitos: Java 25, Gradle (wrapper incluso) e Ollama em `http://localhost:11434`
com o modelo `lfm3-audio` disponível.

1. Conferir/ter o modelo:

```powershell
ollama list
# se lfm3-audio não aparecer:
ollama pull lfm3-audio
```

2. Subir a aplicação (na pasta `05-spring-ai`):

```powershell
.\gradlew.bat bootRun
```

3. Esperar no log: `Started BudgetingApplication ... Tomcat started on port 8080`.

Configuração principal em `src/main/resources/application.properties`:

- `spring.ai.openai.base-url=http://localhost:11434`
- modelo chat/transcrição/fala: `lfm3-audio`
- transcrição: `language=pt`, `response-format=text`
- fala: `voice=female`, `response-format=wav`

---

## Como testar o fluxo principal

### 1) Áudio → resposta em voz (fluxo completo)

Envie um áudio (ex.: gravação dizendo "Gastei 35 reais no mercado"):

```powershell
curl.exe -s -o resposta_ia.wav -w "HTTP=%{http_code} size=%{size_download} type=%{content_type}\n" `
  -X POST http://localhost:8080/transactions/ai `
  -F "file=@Caminho\para\audio.wav"
```

Esperado: `HTTP=200`, `type=audio/wav` e um WAV grande (vários MB).
Confirme a gravação:

```powershell
curl.exe -s http://localhost:8080/transactions/GROCERIES
```

Deve aparecer a transação com descrição e valor extraídos do áudio.

> O TTS local demora **~40 segundos** por requisição (modelo local). É normal, não é erro.

### 2) Acento no endpoint de texto

Para `POST /v1/chat/completions`, mande `Content-Type: application/json; charset=utf-8`.
No Windows, o `curl.exe` pode mandar `application/x-www-form-urlencoded` e retornar 415 —
isso é do **cliente**, não do app. Prefira:

```powershell
$body = '{"model":"budgeting-assistant","messages":[{"role":"user","content":"Gastei 20 reais na farmácia"}]}'
Invoke-RestMethod -Uri "http://localhost:8080/v1/chat/completions" -Method Post `
  -ContentType "application/json; charset=utf-8" -Body $body
```

Esperado: resposta com categoria `PHARMA` (a IA entendeu "farmácia") e a transação registrada.

---

## O que aprendi / decisões

- **Tool calling é execução real**: a ferramenta roda e grava no banco, portanto é validada pela leitura do banco, não pelo texto.
- **Runtime local tem limites de formato**: Ollama aceita só 'wav' e 'pcm' e vozes 'feminina' e 'masculina' — o erro vem do runtime, não do código.
- **Opção no call site vale mais que propriedade**: se o código cria suas próprias opções, mudar 'application.properties' não basta; o ajuste vai no ponto da chamada.
- **Encoding se verificável**: o servidor aceitou UTF-8 corretamente; o que parecia corrupção era a exibição no console. Confirmei lendo o valor no banco ("Farmácia" com acento).
- **Processo antigo na porta**: ao trocar código, garantir que o processo anterior foi parado, senão a resposta velha mascara o fix.

---

## Estrutura resumida

```
src/main/java/dio/budgeting/
  domain/            entidades e contrato do repositório
  application/       use cases (persistir, listar) + inputs/outputs
  infrastructure/
    http/            controllers (transações e API compatível OpenAI)
    persistence/     entidade JPA + repositórios
src/main/resources/
  application.properties
  prompts/system-message.st
```

---

## Nota

Este README descreve o estado verificado no ambiente local (Ollama + `lfm3-audio`, H2,
Spring Boot 4.0.5 / Spring AI 2.0.0-M4). Se rodar com outro runtime/porta, ajuste caminhos
e modelo conforme necessário.
