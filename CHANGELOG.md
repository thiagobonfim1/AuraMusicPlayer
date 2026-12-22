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

## Etapa 7 — Visualizador musical
- Adicionado visualizador em tempo real com espectro FFT e waveform capturado da sessão de áudio.
- Integração com o ID da sessão de áudio exposto pelo PlayerConnection.
- Ciclo de vida do Android Visualizer vinculado à reprodução e liberação segura do recurso.
- Letras LRC permanecem independentes e selecionadas manualmente, conforme comportamento funcional informado pelo usuário.
