# AURA Music Player — Etapa 9: Persistência

## Entregas

- Favoritos persistentes por ID da faixa, com alternância pelo botão de coração na Biblioteca.
- Filtros na Biblioteca: Todas, Favoritas e Recentes.
- Histórico com até 100 faixas, ordenado da mais recente para a mais antiga; uma faixa repetida é movida para o topo.
- Fila de reprodução salva com IDs, índice atual, posição em milissegundos e estado play/pause.
- Restauração da fila e da posição quando o serviço de reprodução volta a iniciar e as faixas ainda estão disponíveis na biblioteca.
- Atualização periódica do estado da reprodução a cada cinco segundos e salvamento em mudanças de faixa, fila, posição e estado de reprodução.
- Categorias Favoritas e Tocadas recentemente expostas também no catálogo MediaLibraryService para clientes compatíveis, incluindo Android Auto.
- Widget continua ligado ao mesmo player do serviço; portanto, controla a fila restaurada e mostra o estado atual.
- A tela principal acompanha o cache da biblioteca em segundo plano, sem exigir que o usuário toque em Atualizar toda vez que abrir o aplicativo.

## Armazenamento

Os dados são guardados localmente em SharedPreferences, com listas de IDs em JSON. Não há conta, sincronização em nuvem ou envio de dados. O histórico é limitado a 100 itens para manter o armazenamento pequeno.

## Limitações importantes

- A retomada depende de a faixa continuar acessível no MediaStore. Arquivos removidos, movidos ou com permissões revogadas são ignorados ao reconstruir a fila.
- A posição é salva periodicamente (a cada cinco segundos) e em eventos do player; em encerramento forçado pelo sistema pode haver pequena perda do progresso mais recente.
- A restauração automática depende de o serviço ser iniciado novamente pelo aplicativo, Android Auto ou widget. O Android pode encerrar serviços em segundo plano conforme as regras de energia do fabricante.
- Favoritos e histórico ficam no dispositivo. Reinstalar o aplicativo ou limpar os dados remove essas informações.
- O widget não oferece uma tela própria de favoritos; ele controla a reprodução ativa.

## Como testar

1. Instale a versão 1.2.0 e conceda acesso à música.
2. Abra Biblioteca, marque algumas faixas com o coração e confirme o filtro Favoritas.
3. Reproduza músicas diferentes e confirme a ordem em Recentes.
4. Inicie uma faixa, avance alguns minutos e feche o aplicativo sem limpar os dados.
5. Abra novamente ou conecte ao Android Auto; confirme se a fila, a faixa e a posição foram recuperadas.
6. Teste Play/Pause, Anterior e Próxima no widget e confira se o player e o estado visual acompanham os comandos.
7. No Android Auto, confira as categorias Todas as músicas, Artistas, Favoritas e Tocadas recentemente.

## Verificação de build

O pacote inclui o workflow GitHub Actions para executar `testDebugUnitTest` e `assembleDebug`. A estrutura e os arquivos do ZIP foram verificados localmente; não foi possível executar um build Android real neste ambiente por ausência de Gradle/Android SDK. A compilação e os testes em aparelho devem ser confirmados pelo workflow e em dispositivo físico.
