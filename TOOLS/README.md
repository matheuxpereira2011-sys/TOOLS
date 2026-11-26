# TOOLS — Android Hacking Control Panel

App Android nativo (Java, **sem AppCompat**, minSdk 21 / Android 5.0, targetSdk 34). Tema preto + verde Matrix, fonte monoespaçada.
Única dependência: `androidx.webkit` (somente `ProxyController`).

## Módulos
| Classe | Função |
|---|---|
| `MainActivity` + `DashboardManager` | Painel: estado **real** de rede, navegador, Termux, proxy, nº de atalhos, ferramentas disponíveis |
| `BrowserActivity` + `BrowserData` | WebView com abas, URL/pesquisa (DuckDuckGo), voltar/avançar/atualizar, histórico, favoritos, modo privado, cookies, limpeza de dados |
| `TerminalActivity` + `TerminalManager` | Detecta/abre Termux, favoritos por categoria, envio de comandos **com confirmação**, instruções de instalação |
| `PrivacyActivity` + `PrivacyManager` + `ProxyManager` | IP público (HTTPS), estado da conexão, proxy HTTP/SOCKS5, testes |
| `ShortcutsActivity` + `ShortcutManager` | Atalhos (link / comando Termux / app): nome, descrição, categoria, ícone, executar/editar/excluir |

## Compilar o APK
**Android Studio:** `File > Open` na pasta → Sync → `Build > Build APK(s)` (JDK 17).
**Terminal:** `./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
**Sem instalar nada:** suba a pasta para um repositório GitHub; o workflow `.github/workflows/build.yml` compila e publica o APK como artefato ("Actions").
**Release assinado:** crie um keystore e passe
`-PTOOLS_KEYSTORE=/caminho/key.jks -PTOOLS_STORE_PASSWORD=... -PTOOLS_KEY_ALIAS=... -PTOOLS_KEY_PASSWORD=...` em `./gradlew :app:assembleRelease`. Sem essas propriedades, o release sai sem assinatura.

## Decisões de segurança
- **Só HTTPS.** `http://` (digitado ou redirecionamento) é bloqueado no código, porque no Android 5.x o sistema não bloqueia tráfego em texto puro.
- **Certificado inválido = bloqueio.** `onReceivedSslError` sempre chama `handler.cancel()`; nunca `proceed()`. Nenhuma atualização de certificado é simulada: vale a lista de CAs do sistema.
- Conteúdo misto bloqueado, acesso a arquivos desativado, cookies de terceiros bloqueados, geolocalização/câmera negadas.
- **Proxy fail-closed:** se o proxy está ativo e o WebView não suporta `PROXY_OVERRIDE`, o navegador é bloqueado em vez de navegar fora do proxy.
- Comandos do Termux **nunca** são enviados sem você ver e confirmar o texto exato.

## Limitações conhecidas (Android 5.0)
1. **Certificados raiz antigos:** Android 5.x não tem a raiz ISRG (Let's Encrypt) → alguns sites darão "autoridade não confiável" e serão bloqueados (correto, não é contornado). Atualizar o *Android System WebView* ajuda no navegador.
2. **Proxy no navegador** depende do WebView instalado (precisa suportar `PROXY_OVERRIDE`). Testes de IP/conectividade usam `java.net.Proxy` e funcionam em qualquer versão. Sem autenticação de proxy. Não é VPN do sistema e **não garante anonimato**.
3. **Troca periódica de proxies:** não implementada (exigiria lista de servidores autorizada).
4. **Modo privado:** o WebView antigo não tem perfis separados. Privado = sem histórico + sem cache; ao sair/fechar, cookies/cache/storage do WebView são apagados (inclusive os da navegação normal).
5. **Termux:** versões atuais exigem Android 7+; no 5/6 é necessária uma versão legada (verifique). Para encaminhar comandos: instale o Termux, rode `echo "allow-external-apps=true" >> ~/.termux/termux.properties && termux-reload-settings`, e conceda a permissão `RUN_COMMAND` quando o TOOLS pedir. No Android 5/6 reinstale o TOOLS depois do Termux (permissões são resolvidas na instalação). Se o Termux recusar, o comando é copiado para a área de transferência.
6. **Lista de apps** (atalhos) usa `<queries>` (Android 11+); nada de `QUERY_ALL_PACKAGES`.

## Checklist de testes (execute no aparelho/emulador API 21)
- [ ] Instala e abre (painel mostra status real; gire a tela: layout em 2 colunas na paisagem)
- [ ] Browser: `https://example.com` abre; `https://expired.badssl.com` e `https://self-signed.badssl.com` ficam **bloqueados**; `http://example.com` bloqueado
- [ ] Abas: criar, trocar, fechar; histórico e favoritos persistem após fechar o app
- [ ] Modo privado: sem entradas novas no histórico; ao desligar, cookies somem
- [ ] Shortcuts: criar, editar, excluir, executar (link, app, Termux); reabrir o app e conferir persistência
- [ ] Terminal: sem Termux mostra instruções; com Termux: abrir, executar `echo ok` (confirmação aparece)
- [ ] Privacy: IP público; salvar proxy, ativar/desativar, "Testar via proxy"
- [ ] Offline (modo avião): painel mostra OFFLINE em vermelho; IP/teste mostram erro, sem travar
