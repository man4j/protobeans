# protobeans

## HTTP-сессии в PostgreSQL

Добавьте зависимость `org.protobeans:protobeans-spring-session` и аннотацию
`@EnablePostgreSqlSession` на класс конфигурации приложения. Spring Session использует
PostgreSQL `DataSource` и его `PlatformTransactionManager`. Оба бина предоставляют
`@EnableMyBatis` и `@EnablePostgreSql`. Для отдельной базы сессий отметьте её источник
`@SpringSessionDataSource`, а соответствующий менеджер транзакций `@SpringSessionTransactionManager`.
В связке с ProtoBeans MVC и Undertow фильтр Spring Session регистрируется перед Spring Security.

Включите [SQL для таблиц сессий](modules/spring-session/src/main/resources/org/protobeans/session/schema-postgresql-jsonb.sql)
в миграции выбранной базы. Столбец `SPRING_SESSION_ATTRIBUTES.ATTRIBUTE_BYTES` имеет тип
`jsonb`. Если база уже использует стандартные таблицы Spring Session с `bytea`, для перехода
на `jsonb` потребуется отдельная миграция или создание нового хранилища сессий.
Миграция `V2__spring_session.sql` в примере webapp содержит копию исходной схемы модуля.
Последующие изменения схемы действующей базы вносятся новой миграцией.

```java
@EnablePostgreSqlSession(maxInactiveIntervalInSeconds = 1800)
```

Тайм-аут по умолчанию составляет 30 минут. Spring Session использует cookie `SESSION`,
её можно настроить бином `CookieSerializer`. Модуль использует отдельный Jackson-маппер с
поддержкой стандартных типов Spring Security. Сериализация исключает `Authentication.credentials`
и `UserDetails.password`. Jackson восстанавливает прикладные типы по имени класса из JSON.
Конфигурация рассчитана на таблицы сессий, в которые приложение пишет собственный JSON.

Операции с хранилищем выполняются в коротких JDBC-транзакциях `REQUIRES_NEW` на том же
`DataSource`. Если запись атрибута завершится ошибкой, сохранение сессии откатится целиком.
Если операция выполняется внутри бизнес-транзакции на том же источнике, на время операции
сессии потребуется дополнительное соединение из пула.

### «Запомнить меня» через Spring Session

Чтобы `@EnableSecurity` использовала Spring Session для «Запомнить меня», добавьте
`@EnableSpringSessionRememberMe` рядом с `@EnablePostgreSqlSession`. По умолчанию при входе
проверяется параметр `remember-me`. Для другой формы можно задать `parameterName`.
Обе реализации запоминают вход только при отмеченном чекбоксе.

Цепочка безопасности выбирает `SpringSessionRememberMeServices` по интерфейсу
`RememberMeServices`. Штатный токеновый бин `rememberMeServices` используется как резервный.
Его cookie выдаётся при успешном входе с подтверждённым паролем и восстанавливает парольный
фактор. При обращении к защищённой странице без второго фактора Spring Security направляет
пользователя на парольный вход. На форме ввода кода туда же ведёт ссылка «Получить новый код».
Spring Session задаёт запомненной сессии тайм-аут неактивности в 30 дней и выдаёт постоянную cookie
`SESSION`. Чтобы задать другой тайм-аут, укажите `validitySeconds` в секундах, например
`@EnableSpringSessionRememberMe(validitySeconds = 604_800)` для семи дней. При обычном входе
действует `maxInactiveIntervalInSeconds`. После удаления или истечения сессии нужен новый вход.

При собственном контроллере входа внедряйте `RememberMeServices` и вызывайте `loginSuccess`
после успешной аутентификации. Чтобы запомнить вход со всеми факторами MFA, вызывайте его после
проверки последнего фактора. В примере webapp парольный вход выпускает код и предлагает ввести его.
Форма кода открывается после проверки пароля. Чекбокс отправляется вместе с кодом.
Если отправить код напрямую до ввода пароля, Spring Session может запомнить сессию только с фактором кода.
Последующий парольный вход выпускает новый код, который нужен для завершения входа.
К моменту сохранения ответа идентификатор существующей сессии должен быть обновлён,
чтобы Spring Session выписала постоянную cookie. Если вы определили свой бин
`DefaultCookieSerializer`, задайте ему `rememberMeRequestAttribute` со значением
`SpringSessionRememberMeServices.REMEMBER_ME_LOGIN_ATTR`.
