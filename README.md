# Xô Golpe!

**Só toca quem você conhece.** App Android de código aberto que acaba com as ligações de spam e de números desconhecidos.

Diferente dos apps de "lista de spam" (que sempre ficam pra trás, porque os golpistas trocam de número), o Xô Golpe inverte a lógica:
ele usa o **filtro de chamadas oficial do Android** (`CallScreeningService`) e decide **antes de o celular tocar**:
quem está nos seus contatos toca, o resto não.

<p>
<img src="docs/screenshots/2-inicio.png" width="200">
<img src="docs/screenshots/4-historico.png" width="200">
<img src="docs/screenshots/5-regras.png" width="200">
<img src="docs/screenshots/6-inicio-escuro.png" width="200">
</p>

## O que ele faz

| Situação                                         | O que acontece                       |
|--------------------------------------------------|--------------------------------------|
| Número salvo nos contatos                        | ✅ Toca normal                       |
| Número na sua lista "Sempre tocam"               | ✅ Toca normal                       |
| Começa com 0303 (telemarketing) ou outro prefixo | ⛔ Bloqueado, sempre                 |
| Número oculto/privado                            | ⛔ Bloqueado (pode desligar)         |
| Operadora avisa que o número é falsificado       | ⛔ Bloqueado (Android 11+)           |
| Você ativou "Esperando uma ligação?"             | ✅ Desconhecidos tocam por 30min/1h/3h |
| Mesmo número ligou 2x em 3 minutos               | ✅ A 2ª toca (pode ser urgente)      |
| Qualquer outro desconhecido                      | ⛔ Recusado sem tocar                |

Tudo fica no **Histórico**: toque num número para liberá-lo pra sempre ou bloquear o prefixo dele.
Prefere não recusar? Ative **"Só silenciar"**: a ligação chega, mas sem tocar.

**Privacidade:** o app não tem permissão de internet. Nada sai do seu celular.

## Instalar

**📲 Baixar o app:** https://github.com/rodrigo13gomesdacosta-lgtm/bloqueador/releases/latest/download/XoGolpe.apk

**Jeito fácil (sem programar):** na aba **Actions** do GitHub, abra a última execução bem-sucedida e baixe
**XoGolpe-apk**. Descompacte, mande o `app-debug.apk` pro celular e instale
(o Android vai pedir para permitir "instalar apps desconhecidos").

**Pelo Android Studio:** abra esta pasta, ligue o celular com depuração USB e clique em ▶ Run.

**Pela linha de comando:** `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`

### Primeira vez
1. Abra o app e toque em **Ativar**. Escolha *Xô Golpe* como app de filtro de chamadas.
2. Toque em **Permitir** para o app ver seus contatos.
3. Pronto: aparece "Você está protegido".

> Só um app pode ser o filtro de chamadas por vez. Se você usa Truecaller/Hiya, eles deixam de filtrar.
> Requer **Android 10 ou mais novo**.

## Como funciona (para quem quer mexer)

```
app/src/main/java/com/ze/bloqueador/
├── core/                    ← Kotlin puro, sem Android: fácil de testar
│   ├── RuleEngine.kt        ← o "cérebro": decide bloquear ou deixar tocar
│   └── PhoneNumbers.kt      ← compara e formata números brasileiros
├── CallBlockerService.kt    ← o Android chama aqui antes de tocar (Screener)
├── Store.kt                 ← configurações e histórico (só no aparelho)
├── MainActivity.kt          ← as 3 abas: Início, Histórico, Regras
├── Ui.kt / FlowLayout.kt    ← cores (claro/escuro) e componentes visuais
└── TimeText.kt              ← "há 5 min", contagem regressiva
```

A tela é montada em código (sem XML) e o app **não usa nenhuma biblioteca externa**: só o Android.

## Testes

```bash
./gradlew testDebugUnitTest               # 85 testes
./gradlew testDebugUnitTest -Pscreenshots # + gera as imagens em docs/screenshots
```

Os testes cobrem as regras de bloqueio, a resposta enviada ao Android (testada em Android 10, 11 e 13),
o armazenamento e a tela inteira em Android 10 e 13 (botões, abas, listas, modo escuro, atualização ao vivo),
usando [Robolectric](https://robolectric.org). O GitHub roda tudo a cada mudança.

## Contribuir

Veja [CONTRIBUTING.md](CONTRIBUTING.md). Ideias bem-vindas:
- Agenda de horários (ex.: liberar desconhecidos em horário comercial)
- Bloqueio por DDD
- Exportar/importar as listas
- Widget na tela inicial

## Licença

[MIT](LICENSE): use, modifique e distribua à vontade.

---

# Minhas Finanças Controladas

App Android (pasta `financas/`) para anotar gastos e entradas, ver quanto sobra no mês, para onde foi o dinheiro e
quanto está guardado em cada caixinha. Os dados ficam só no celular (sem permissão de internet), com cópia de segurança
para copiar e importar.

**📲 Baixar o app:** https://github.com/rodrigo13gomesdacosta-lgtm/bloqueador/releases/download/financas/MinhasFinancas.apk

A tela é a página `financas/src/main/assets/index.html`, aberta num WebView. O GitHub gera o APK a cada mudança na pasta
`financas/` (workflow *Minhas Finanças (APK)*) e o publica na Release `financas`.
