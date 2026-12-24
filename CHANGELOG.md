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
