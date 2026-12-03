# Moduł AI — SPAI

## Funkcjonalności

- Generowanie harmonogramu za pomocą OpenRouter API.
- Wykorzystanie bezpłatnych modeli językowych.
- Generowanie harmonogramu w języku polskim.
- Obsługa pytań uzupełniających.
- Walidacja dat i godzin.
- Wykrywanie nakładających się zadań.
- Generowanie unikalnych identyfikatorów UUID.
- Obsługa błędów generowania.

## Konfiguracja

Klucz API należy przekazać przez zmienną środowiskową `OPENROUTER_API_KEY`.

Model: `openrouter/free`.

## Testowanie

Testy automatyczne:

`./mvnw test`

Test rzeczywistego połączenia z AI:

`RUN_AI_LIVE_TEST=true ./mvnw -Dtest=AiLiveTest test`

## Wyniki testów

- Testy backendu: 2/2 PASS.
- Testy walidatora AI: 7/7 PASS.
- Test rzeczywistego generowania: 1/1 PASS.

## Wykryty i naprawiony błąd

Walidator akceptował format czasu HH:mm:ss zamiast wymaganego HH:mm.

Dodano sprawdzanie formatu czasu przed jego przetworzeniem.

Ponowne testowanie zakończyło się pomyślnie. Nie wykryto regresji w wykonanych testach.

## Dalsza integracja

Moduł udostępnia endpoint POST /plans/generate.

Integracja z frontendem oraz konfiguracja dostępu w Spring Security pozostają do wykonania.