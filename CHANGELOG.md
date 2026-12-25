# Changelog

## 1.0.0 — Base inicial
- Estrutura Android nativa Kotlin/Compose.
- Media3 playback service, MediaStore library, LRC parser, equalizer controller e widget inicial.
- Testes unitários do parser LRC.

## Etapa 3 — Controles do modo automotivo
- Os botões Anterior, Reproduzir/Pausar e Próxima do modo automotivo agora chamam os mesmos comandos do player principal.
- Mantida a arquitetura Media3 com reprodução em serviço separado.
- Próxima validação necessária: executar o workflow no GitHub e testar reprodução em aparelho Android real.


## Etapa 4 — Player completo
- Criada tela dedicada de reprodução com capa ilustrativa, título, artista e álbum.
- Adicionado acompanhamento do estado do MediaController (reproduzindo/pausado).
- Adicionada barra de progresso com busca (seek) para posição escolhida.
- Exibidos tempo decorrido e duração da faixa.
- Mini-player da tela inicial agora reflete título, artista e estado de reprodução do serviço.
- Mantidos controles de faixa anterior, próxima e reproduzir/pausar.

Validação: alterações preparadas; a compilação Android deve ser confirmada no GitHub Actions.

## Etapa 5 — Equalizador conectado (2026-12-22)
- Conectado o EqualizerController à sessão de áudio do ExoPlayer no serviço.
- Adicionado painel com presets Flat, Rock, Pop, Jazz, Clássico e Eletrônica.
- Adicionados controles de 5 bandas, reforço de graves e virtualizador.
- Incluído mapeamento dos cinco controles da interface para as bandas suportadas pelo dispositivo.
- Os efeitos são liberados junto com o serviço e recriados quando a sessão de áudio muda.
- Os efeitos nativos dependem do suporte do aparelho/firmware e exigem uma sessão de reprodução ativa.

## Etapa 7 — Visualizador musical (revisão completa)
- Substituída a animação estática por captura real via Android `Visualizer`.
- Espectro FFT de 40 barras e modo waveform capturado da sessão ativa.
- ID da sessão publicado pelo serviço e consultado pelo PlayerConnection, sem depender de propriedade inexistente no MediaController.
- Permissão RECORD_AUDIO solicitada somente ao abrir a aba Áudio; estados de erro/indisponibilidade são exibidos.
- Ciclo de vida do Visualizer vinculado à sessão e liberação do recurso ao sair/pausar/trocar sessão.
- Equalizador agora preserva e reaplica bandas, BassBoost, Virtualizer e estado habilitado ao trocar sessão.
- Corrigida a liberação do ExoPlayer no encerramento do serviço.
- Letras LRC permanecem independentes e selecionadas manualmente, com destaque sincronizado.

## Revisão da Etapa 7 — interface do visualizador
- Visualizador movido para o topo da aba Áudio, com painel ampliado de 250 dp e título em destaque.
- Removida a posição anterior abaixo de todos os controles do equalizador, que exigia rolagem e tornava o recurso pouco visível.
- Indicador agora distingue sessão conectada de recebimento real de amostras FFT/waveform.

## Etapa 8 — Android Auto e widget funcional
- Implementada árvore de biblioteca Media3 com todas as músicas, artistas e pesquisa.
- Adicionada declaração de compatibilidade Android Auto no Manifest e `automotive_app_desc.xml`.
- Catálogo usa cache e atualiza MediaStore em segundo plano.
- Widget ganhou controles reais de faixa anterior, play/pause e próxima faixa.
- Widget reflete título, artista e estado de reprodução.
- Versão do app atualizada para 1.1.0 (versionCode 2).

## 1.2.0 — Etapa 9
- Persistência local de favoritos, histórico e fila de reprodução.
- Retomada da faixa, posição e estado de reprodução ao reiniciar o serviço.
- Filtros Todas/Favoritas/Recentes na Biblioteca.
- Favoritas e Tocadas recentemente no catálogo MediaLibraryService.
- Atualização contínua da tela a partir do cache local da biblioteca.

## [1.3.0] - Etapa 10
- Adicionada tela dedicada para fila de reprodução.
- Adicionadas ações para tocar faixa, tocar a seguir, mover, remover e limpar fila.
- Adicionados modos de aleatório e repetição (off/todas/uma).
- Persistência de shuffle/repeat e preservação de itens repetidos na fila salva.

## 1.4.0 — Etapa 11
- Biblioteca com filtros cumulativos por artista, álbum e ano.
- Criação e persistência local de playlists.
- Reprodução de playlists e adição de playlists à fila atual.
- Importação/exportação M3U/M3U8 em UTF-8 e compartilhamento pelo Android Sharesheet.
- Correspondência de faixas por ID/URI/caminho e fallback por título, artista e álbum.


## 1.4.1 — Filtros pesquisáveis
- Pesquisa digitável nos menus de Artista, Álbum e Ano, com atualização instantânea das opções.
- Seleção aplica o filtro imediatamente e atualiza os resultados.
- Opções dependentes dos demais filtros ativos.


## 1.4.2
- Corrigido resultado vazio visual na tela de filtros: músicas compatíveis agora aparecem imediatamente.
- Estado dos filtros de artista, álbum e ano preservado ao navegar entre abas.
- Adicionado botão para limpar todos os filtros de uma vez.
- Permite iniciar a reprodução tocando em uma música do resultado filtrado.

## 1.5.0 — Etapa 12
- Busca instantânea na tela Listas por título, artista e álbum.
- Busca preservada ao navegar entre abas e combinável com os filtros existentes.
- Editor de metadados MediaStore para título, artista, álbum e ano.


## 1.5.1 — Etapa 13: editor de metadados funcional
- Corrigido o fluxo de gravação do editor para tratar as permissões de escrita do Android.
- Android 11+: consentimento via `MediaStore.createWriteRequest`.
- Android 10: tratamento de `RecoverableSecurityException`.
- Android 8/9: solicitação de `WRITE_EXTERNAL_STORAGE` em tempo de execução.
- Atualização automática da biblioteca após a gravação autorizada.
- Mensagens de erro mais claras quando a autorização é negada ou a gravação falha.


## Versão 1.5.2 — Editor de tags no arquivo

- Substituído o ajuste somente do índice MediaStore por gravação das tags no próprio arquivo de áudio usando jaudiotagger 3.0.1.
- Campos editáveis: título, artista, álbum, ano, gênero, número da faixa, número do disco, compositor, comentário e letra incorporada.
- Suporte de biblioteca para MP3/ID3, FLAC/Vorbis Comments, OGG e MP4/M4A, além de outros formatos reconhecidos pelo jaudiotagger.
- Fluxo de autorização de escrita do Android 10/11+ e compatibilidade com a autorização recuperável do Android 10.
- Edição em arquivo temporário e cópia de volta somente após o commit da tag.
- Campos adicionais deixados vazios são preservados, evitando apagar metadados que ainda não são exibidos no formulário.
- A capa incorporada ainda não é editável nesta versão.


## Versão 1.5.3 — Correção do editor de tags e capa incorporada
- Corrigido o acesso à API jaudiotagger: uso explícito de `getTagOrCreateAndSetDefault()` e tipo `Tag`.
- Adicionada seleção de imagem pelo seletor de documentos do Android.
- A capa selecionada é incorporada às tags do arquivo de áudio com `AndroidArtwork`, sem depender de `javax.imageio`.
- A imagem é limitada a 15 MB; a capa anterior é substituída somente quando uma nova imagem é escolhida.
- Mantida a atualização da biblioteca após salvar.
- Build Android ainda precisa ser confirmado no GitHub Actions/Android Studio.
