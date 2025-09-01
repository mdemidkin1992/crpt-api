package ru.mdemidkin.crptapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public class CrptApi implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(CrptApi.class);

    private static final String BASE_URL = "https://ismp.crpt.ru";
    private static final String CREATE_DOCUMENT_ENDPOINT = "/api/v3/lk/documents/create";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Semaphore semaphore;
    private final ScheduledExecutorService executorService;

    public CrptApi(TimeUnit timeUnit, int requestLimit) {
        this.objectMapper = new ObjectMapper();
        this.httpClient = HttpClient.newHttpClient();
        this.semaphore = new Semaphore(requestLimit);
        this.executorService = new ScheduledThreadPoolExecutor(1);

        executorService.scheduleAtFixedRate(
                () -> semaphore.release(requestLimit - semaphore.availablePermits()),
                1, 1, timeUnit);
    }

    @Override
    public void close() {
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
        }
    }

    public String createDocument(String documentFormat,
                                 String productDocument,
                                 String productGroup,
                                 String signature,
                                 String type,
                                 String token) throws InterruptedException {
        semaphore.acquire();

        try {
            LOGGER.info("Отправка документа на ввод товара в оборот");

            CreateDocumentRequest request = new CreateDocumentRequest(
                    documentFormat,
                    productDocument,
                    productGroup,
                    signature,
                    type);

            String requestBody = objectMapper.writeValueAsString(request);
            HttpRequest httpRequest = createHttpRequest(productGroup, token, requestBody);
            HttpResponse<String> httpResponse = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

            if (httpResponse.statusCode() == 200) {
                LOGGER.info("Получен успешный ответ");
                var response = objectMapper.readValue(httpResponse.body(), CreateDocumentResponse.class);
                return response.value;
            } else {
                LOGGER.info("Ошибка отправки запроса к API");
                var errorResponse = objectMapper.readValue(httpResponse.body(), ErrorResponse.class);
                throw new CrptApiException(getErrorMessage(errorResponse));
            }
        } catch (InterruptedException ie) {
            LOGGER.error("Запрос к API был прерван");
            throw ie;
        } catch (Exception e) {
            LOGGER.error("Ошибка отправки запланированного запроса к API");
            throw new CrptApiException("Ошибка отправки запланированного запроса к API: " + e.getMessage(), e);
        }
    }

    private HttpRequest createHttpRequest(String productGroup, String token, String requestBody) {
        return HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + CREATE_DOCUMENT_ENDPOINT + "?pg=" + productGroup))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();
    }

    private String getErrorMessage(ErrorResponse errorResponse) {
        return errorResponse.errorMessage != null
                ? errorResponse.errorMessage
                : errorResponse.message;
    }

    public static class CrptApiException extends RuntimeException {
        public CrptApiException(String message) {
            super(message);
        }

        public CrptApiException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static class CreateDocumentRequest {
        @JsonProperty("document_format")
        private String documentFormat;
        @JsonProperty("product_document")
        private String productDocument;
        @JsonProperty("product_group")
        private String productGroup;
        @JsonProperty("signature")
        private String signature;
        @JsonProperty("type")
        private String type;

        public CreateDocumentRequest(String documentFormat, String productDocument,
                                     String productGroup, String signature, String type) {
            this.documentFormat = documentFormat;
            this.productDocument = productDocument;
            this.productGroup = productGroup;
            this.signature = signature;
            this.type = type;
        }

        public CreateDocumentRequest() {
        }

        public String getDocumentFormat() {
            return documentFormat;
        }

        public String getProductDocument() {
            return productDocument;
        }

        public String getProductGroup() {
            return productGroup;
        }

        public String getSignature() {
            return signature;
        }

        public String getType() {
            return type;
        }
    }

    public static class CreateDocumentResponse {
        @JsonProperty("value")
        private String value;

        public CreateDocumentResponse(String value) {
            this.value = value;
        }

        public CreateDocumentResponse() {
        }

        public String getValue() {
            return value;
        }

        public void setValue(String value) {
            this.value = value;
        }
    }

    public static class ErrorResponse {
        @JsonProperty("code")
        private String code;
        @JsonProperty("error_message")
        private String errorMessage;
        @JsonProperty("description")
        private String description;
        @JsonProperty("error")
        private String error;
        @JsonProperty("message")
        private String message;
        @JsonProperty("timestamp")
        private String timestamp;
        @JsonProperty("path")
        private String path;

        public ErrorResponse(String code, String errorMessage, String description) {
            this.code = code;
            this.errorMessage = errorMessage;
            this.description = description;
        }

        public ErrorResponse() {
        }

        public void setCode(String code) {
            this.code = code;
        }

        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public void setError(String error) {
            this.error = error;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public void setTimestamp(String timestamp) {
            this.timestamp = timestamp;
        }

        public void setPath(String path) {
            this.path = path;
        }
    }
}
