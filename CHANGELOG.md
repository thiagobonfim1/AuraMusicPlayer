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
