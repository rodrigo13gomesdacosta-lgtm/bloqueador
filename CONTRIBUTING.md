# Como contribuir

Que bom que você quer melhorar o Bloqueador! 🎉

1. Faça um *fork* e crie um *branch* (`git checkout -b minha-melhoria`).
2. Faça a mudança e **rode os testes**: `./gradlew testDebugUnitTest`.
3. Mexeu na tela? Gere as imagens novas com `./gradlew testDebugUnitTest -Pscreenshots`
   e confira em `docs/screenshots/`.
4. Abra um *Pull Request* explicando o que mudou e por quê.

## Onde mexer

| Quero...                              | Arquivo                                  |
|---------------------------------------|------------------------------------------|
| Mudar **quem é bloqueado**            | `core/RuleEngine.kt` (Kotlin puro)       |
| Mudar como números são comparados     | `core/PhoneNumbers.kt`                   |
| Mudar a **tela**                      | `MainActivity.kt`, cores em `Ui.kt`      |
| Mudar o que acontece com a ligação    | `CallBlockerService.kt` (`Screener`)     |
| Salvar uma configuração nova          | `Store.kt`                               |

## Regras da casa

- **Privacidade primeiro:** o app não usa internet. Nada de rastreamento, anúncios ou envio de dados.
- **Na dúvida, deixa tocar:** se algo der erro, a ligação passa. Perder uma ligação importante é pior que receber um spam.
- Toda regra nova precisa de teste em `RuleEngineTest`.
- Sem bibliotecas extras sem necessidade: o app é pequeno de propósito.
