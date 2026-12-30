# protobeans

## Сборка и версии

Обычная сборка `mvn clean verify` включает только библиотеки. Профиль `examples` добавляет
примеры в ту же сборку Maven. Они используют локальные модули без предварительного
`mvn install`, наследуют версии зависимостей из корневого POM и пропускают публикацию.

```bash
mvn -Pexamples clean test-compile
mvn -Pexamples -pl examples/webapp -am test
```

Для тестов webapp нужен отдельный PostgreSQL. Порт базы задаётся через `-Dwebapp.db.port`.
Приложение webapp и пример client по умолчанию используют порт `28787`.
Для другого порта передайте обоим процессам одинаковое значение `-Dwebapp.port`.

Для смены версии всех модулей и примеров запустите `./update_child_modules.sh 7.1.2`
с нужной версией. Если версия уже изменена в корневом POM, запустите скрипт без аргументов.

## Swagger UI

Добавьте `@EnableSwagger3` рядом с `@EnableMvc`. Аннотация подключает конфигурации
springdoc для Spring MVC без запуска Spring Boot. По умолчанию `/swagger-ui.html`
перенаправляет на `/swagger-ui/index.html`, а спецификация доступна по `/v3/api-docs`.
В webapp фильтр `springdoc.pathsToMatch=/api/**` задан в `application.properties`,
который приложение подключает через `@PropertySource`.

## Транзакции PostgreSQL и MyBatis

Для приложения достаточно `@EnableMyBatis`. Базовая конфигурация `PostgreSqlJdbcConfig`
из модуля `postgresql-jdbc` создаёт `pgDataSource`, запускает миграции `pgFlyway`
и регистрирует `pgTransactionManager` и `pgTransactionTemplate`. После миграций
`MyBatisConfig` создаёт фабрику и шаблон сессий MyBatis на том же источнике данных.

Для декларативных транзакций используйте `@WithTransaction` на методе Spring-бина.
Транзакция откатывается в том числе при проверяемых исключениях. Для программного
управления используйте `pgTransactionTemplate`.

## Очистка пароля после входа

При обновлении реализуйте `eraseCredentials()` в своих классах `AbstractProfile`
и пересоберите приложение. В примере [UserProfile](examples/webapp/src/main/java/org/protobeans/webapp/example/entity/UserProfile.java)
этот метод присваивает `password = null`. После успешного входа Spring Security
очищает пароль в токене и хеш в профиле пользователя.

Если `ProfileService` кеширует профили, возвращайте для аутентификации отдельный экземпляр,
чтобы очистка не затронула кеш. При смене пароля `@CurrentPassword` получает актуальный
хеш через `ProfileService.getByLogin()`.

## HTTP-сессии в PostgreSQL

Добавьте зависимость `org.protobeans:protobeans-spring-session` и аннотацию
`@EnablePostgreSqlSession` на класс конфигурации приложения. Spring Session использует
PostgreSQL `DataSource` и его `PlatformTransactionManager`. Оба бина предоставляет
`@EnableMyBatis`. Если вы настраиваете их самостоятельно, подключите драйвер PostgreSQL
в приложении. Для отдельной базы сессий отметьте её источник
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
