# CRPT API Client

Клиент для работы с API Честного знака (CRPT) с ограничением количества запросов.
Поддерживает ограничение на количество запросов к API (задается в конструкторе).
При превышении лимита запрос блокирутеся и продолжает выполнение, когда ограничение не превышено.

## Параметры конструктора
- `timeUnit` - единица времени для ограничения запросов
- `requestLimit` - максимальное количество запросов за единицу времени

## Использование

### Try-with-resources
Клиент имлементирует интерфейс `AutoClosable`, можно использовать в try-with-resources.
```java
try (CrptApi api = new CrptApi(TimeUnit.SECONDS, 10)) {
    String result = api.createDocument(...);
} // автоматически вызывается close()
```

### Spring Bean
```java
@Configuration
public class ApiConfig {
    
    @Bean(destroyMethod = "close")
    public CrptApi crptApi() {
        return new CrptApi(TimeUnit.SECONDS, 10);
    }
}
```