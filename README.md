# AURA Music Player — Android

Player Android nativo em Kotlin + Jetpack Compose, com reprodução local via AndroidX Media3.

## Requisitos

- Android Studio Ladybug (ou versão posterior compatível)
- JDK 17
- Android SDK Platform 35
- Gradle 8.9 (o Android Studio pode baixar automaticamente a distribuição indicada em `gradle/wrapper/gradle-wrapper.properties`)

## Abrir e compilar

1. Extraia o ZIP.
2. Abra a pasta `AuraMusicPlayer` no Android Studio.
3. Aguarde o Gradle Sync e aceite a instalação dos componentes do SDK solicitados.
4. Se não houver os scripts `gradlew`/`gradlew.bat` no pacote, use a sincronização do Android Studio ou gere o wrapper com `gradle wrapper --gradle-version 8.9`.
5. Selecione um dispositivo Android 8.0+ ou emulador.
6. Execute `app`.

Para compilar pelo terminal, depois que o wrapper estiver presente:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

No Windows:

```bat
gradlew.bat testDebugUnitTest
gradlew.bat assembleDebug
```

APK debug esperado: `app/build/outputs/apk/debug/app-debug.apk`.

## O que está implementado nesta base

- Interface premium escura em Compose.
- Leitura de músicas locais com MediaStore.
- Reprodução em segundo plano com ExoPlayer/MediaLibraryService.
- Fila de reprodução e controles básicos.
- Equalizador conectado à sessão do ExoPlayer, com presets, cinco controles de banda, BassBoost e Virtualizer (sujeito ao suporte do aparelho).
- Parser LRC e leitor de arquivos de letras via Storage Access Framework.
- Atualização de metadados do MediaStore quando permitido.
- Widget inicial simples.
- Visualizador de áudio em tempo real (FFT e waveform), sujeito à permissão e suporte do dispositivo.
- Tela de modo automotivo com controles ampliados.
- Testes unitários do parser LRC.

## Limitações honestas da versão inicial

Este ZIP é uma base de projeto funcional e extensível, não uma versão final comercial com todos os módulos concluídos.

- O equalizador está conectado à sessão do ExoPlayer. Os efeitos nativos variam por fabricante/rota de áudio e devem ser testados em aparelho físico; alguns dispositivos podem não disponibilizar BassBoost ou Virtualizer.
- Android Auto: o serviço MediaLibraryService e a sessão estão declarados, mas falta implementar catálogo navegável, comandos e validação de qualidade/compatibilidade com o Desktop Head Unit e políticas atuais do Android for Cars. Não considerar Android Auto homologado.
- Modo automotivo: tela de controles ampliados inicial; não substitui a interface certificada do Android Auto.
- Visualizador: implementado com Android `Visualizer`, FFT e waveform em tempo real. Exige permissão `RECORD_AUDIO` e pode ser bloqueado pelo firmware/rota de áudio.
- Waveform: é captura em tempo real; ainda não existe waveform pré-calculado para o arquivo inteiro.
- Letras: parser LRC, seleção manual de arquivo separado e destaque sincronizado com a posição do player implementados.
- Editor: altera metadados indexados pelo MediaStore quando o Android permite; não grava diretamente tags ID3/Vorbis dentro dos arquivos.
- Widget: widget básico abre o aplicativo; controles remotos de play/pause ainda precisam ser conectados ao serviço.
- Sem capa embutida, busca de letras online, backup e restauração completos nesta base.

Esses itens estão explicitamente separados para evitar anunciar funcionalidades que ainda não estão implementadas e para permitir concluir/testar cada módulo com segurança.

## Arquitetura e estabilidade

- A reprodução fica em `AuraPlaybackService`.
- `PlayerConnection` controla a sessão a partir da Activity.
- A leitura da biblioteca roda em Dispatchers.IO.
- `EqualizerController` libera efeitos antes de recriar e em caso de erro.
- `LrcParser` é puro e coberto por testes unitários.

## Próximas etapas recomendadas

1. Adicionar Gradle Wrapper e validar sync em ambiente Android Studio.
2. Conectar estado real do MediaController à UI via StateFlow.
3. Implementar estado de reprodução reativo via `StateFlow` e reduzir polling da Activity.
4. Criar waveform pré-calculado por arquivo com extração em background e cache.
5. Implementar escrita real de tags ID3/Vorbis por formato, usando SAF e testes em cópias.
6. Completar o catálogo `MediaLibrarySession` para Android Auto e validar no Desktop Head Unit.
7. Conectar ações remotas do widget ao serviço e atualizar metadados/capa em tempo real.
8. Adicionar testes instrumentados de reprodução, permissões, visualizador e efeitos em aparelhos suportados.

## Licenças

O código deste projeto é uma base original. As bibliotecas de terceiros permanecem sob suas respectivas licenças. Consulte os termos do AndroidX/Media3 e de cada dependência antes de distribuir.

## Gerar APK automaticamente pelo GitHub Actions

Este projeto inclui `.github/workflows/android.yml`. O GitHub executa os testes unitários e compila um APK de depuração automaticamente.

### Publicar o projeto no GitHub

1. Crie um repositório vazio no GitHub, por exemplo `aura-music-player`.
2. Extraia o ZIP e abra a pasta `AuraMusicPlayer`.
3. Envie todo o conteúdo dessa pasta, incluindo a pasta oculta `.github`, para o repositório.
4. Faça o commit na branch `main` (ou `master`).

Pelo terminal, dentro da pasta do projeto:

```bash
git init
git add .
git commit -m "Initial AURA Music Player project"
git branch -M main
git remote add origin https://github.com/SEU_USUARIO/aura-music-player.git
git push -u origin main
```

Troque `SEU_USUARIO` e a URL pelo endereço do seu repositório.

### Baixar o APK gerado

1. No GitHub, abra a aba **Actions**.
2. Selecione **Android APK**.
3. Abra a execução mais recente e aguarde os testes e a compilação.
4. Na seção **Artifacts**, baixe `aura-music-debug-apk`.
5. Extraia o artifact ZIP. Dentro estará `app-debug.apk`.

Também é possível executar manualmente em **Actions → Android APK → Run workflow**.

### Observações

- O workflow gera um APK **debug**, indicado para testes, não um APK assinado para publicação na Play Store.
- O artifact fica disponível por 30 dias.
- Se falhar, abra a execução e consulte o primeiro passo vermelho para ver o erro.
- Não envie senhas, keystores ou chaves privadas ao repositório.
- Para publicar na Play Store, será necessário configurar assinatura de release usando GitHub Secrets e gerar um Android App Bundle (`.aab`).

### Etapa 3 — modo automotivo
Os controles grandes do modo automotivo estão conectados aos comandos de reprodução do serviço Media3. O modo automotivo é uma tela interna do aplicativo; não substitui a interface certificada do Android Auto. A integração Android Auto ainda requer catálogo navegável e validação com Desktop Head Unit.


## Etapa 4 — Player completo
A tela **Player** agora apresenta metadados da faixa, estado de reprodução, progresso, duração e controles de transporte. A barra de progresso permite avançar ou voltar na faixa. O mini-player da tela inicial acompanha o estado reportado pelo MediaController.

A capa exibida nesta etapa é ilustrativa; a leitura de capas reais dos arquivos será adicionada em uma etapa posterior. A compilação deve ser validada no workflow do GitHub Actions.

## Etapa 6 — Letras sincronizadas
Veja `ETAPA_6_LETRAS.md`. A aba Letras permite selecionar um arquivo LRC local e destaca a linha de acordo com a posição de reprodução.


## Etapa 7 — Visualizador musical

Consulte `ETAPA_7_VISUALIZADOR.md` para detalhes do espectro FFT e waveform em tempo real. As letras LRC continuam sendo selecionadas manualmente em arquivo separado, conforme o fluxo funcional da Etapa 6.

## Etapa 8 — Android Auto e widget
Consulte `ETAPA_8_ANDROID_AUTO_WIDGET.md` para a implementação do catálogo MediaLibraryService, navegação por artistas, pesquisa, controles do widget e roteiro de validação em Android Auto.

## Etapa 9 — Persistência e retomada

A versão 1.2.0 salva favoritos, histórico (até 100 faixas), fila, índice atual e posição de reprodução no dispositivo. A Biblioteca agora oferece filtros Todas, Favoritas e Recentes. As categorias Favoritas e Tocadas recentemente também são disponibilizadas pelo catálogo MediaLibraryService para clientes compatíveis com Android Auto. O serviço mantém o estado do player atualizado periodicamente e tenta restaurar a fila quando volta a iniciar e as faixas continuam acessíveis.

Consulte `ETAPA_9_PERSISTENCIA.md` para limitações e roteiro de teste. A persistência é local: não há sincronização em nuvem.

## Próximas etapas planejadas

- **Etapa 14 — Letras inteligentes:** localizar letras locais, associar arquivos LRC à música e manter a sincronização por faixa.
- **Etapa 15 — Experiência automotiva:** aprimorar controles grandes, navegação segura e apresentação de metadados no Android Auto.
- **Etapa 16 — Personalização e acessibilidade:** temas, cores, organização da biblioteca, gestos e opções de acessibilidade.
- **Etapa 17 — Backup e estabilidade:** exportar/importar favoritos e configurações, ampliar testes e preparar uma versão de distribuição.

As etapas são um roteiro de desenvolvimento; recursos dependentes de permissões, formatos de mídia ou aprovação do Android Auto precisarão ser validados em aparelhos reais.

## Etapa 10 — Fila avançada

A navegação agora inclui a tela **Fila**, com reprodução direta, reposicionamento, tocar a seguir, remoção, limpeza, aleatório e repetição. A ordem e os modos de reprodução são gravados junto ao estado de retomada. Consulte `ETAPA_10_FILA_AVANCADA.md` para o roteiro de validação.

## Etapa 11 — Biblioteca e playlists
Consulte `ETAPA_11_BIBLIOTECA_PLAYLISTS_M3U8.md` para os filtros combinados, playlists, importação/exportação M3U8 e limitações de compartilhamento entre dispositivos.


### Atualização 1.4.1 — filtros pesquisáveis
Os filtros de Artista, Álbum e Ano possuem pesquisa digitável dentro dos menus. As opções são reduzidas enquanto o usuário digita e a biblioteca atualiza os resultados assim que uma opção é selecionada. As listas de opções também acompanham os demais filtros ativos. Consulte `ETAPA_11_1_FILTROS_PESQUISAVEIS.md`.


## Etapa 12 — Busca e edição de metadados
A tela Listas agora permite pesquisar músicas por nome, artista ou álbum em tempo real, combinando a pesquisa com os filtros de artista/álbum/ano. Também há uma ação de edição dos metadados indexados pelo MediaStore. A escrita efetiva depende das permissões e regras do Android; isso não equivale ainda à edição binária universal de tags ID3/Vorbis. Consulte `ETAPA_12_BUSCA_E_EDITOR_METADADOS.md`.


## Etapa 13 — Editor de metadados com autorização do Android

A edição de título, artista, álbum e ano agora trata o fluxo de autorização de escrita do próprio Android:
- Android 11 ou superior: solicita consentimento por `MediaStore.createWriteRequest` antes de gravar.
- Android 10: trata `RecoverableSecurityException` e abre a tela de autorização do sistema.
- Android 8 e 9: solicita `WRITE_EXTERNAL_STORAGE` em tempo de execução quando necessário.
- Após a autorização, tenta novamente a gravação e faz uma nova leitura da biblioteca para refletir os dados atualizados.
- Exibe mensagens específicas quando a permissão é negada ou quando o provedor não permite a alteração.

**Escopo:** esta implementação edita os campos indexados pelo MediaStore. Não promete gravação binária universal de ID3/Vorbis/MP4 nem edição de capa incorporada; esses recursos exigem tratamento próprio por formato e continuam planejados.

Versão do aplicativo: 1.5.1 (versionCode 9).
