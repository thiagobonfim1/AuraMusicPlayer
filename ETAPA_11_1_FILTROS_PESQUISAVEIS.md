# Atualização 1.4.1 — filtros pesquisáveis da biblioteca

## Melhorias
- Os menus de Artista, Álbum e Ano agora incluem campo de pesquisa.
- A lista de opções é filtrada imediatamente conforme o texto digitado, sem precisar confirmar a busca.
- Ao selecionar uma opção, o filtro é aplicado imediatamente e a contagem/lista de músicas correspondentes é recomposta pelo estado do Compose.
- As opções de Artista são atualizadas considerando Álbum e Ano selecionados; as opções de Álbum consideram Artista e Ano; as opções de Ano consideram Artista e Álbum.
- Pesquisa sem diferenciar maiúsculas/minúsculas, botão para limpar o texto e mensagem quando não há correspondências.
- A criação de playlists continua usando o resultado combinado dos três filtros.

## Como usar
1. Abra Biblioteca e playlists.
2. Toque em Artista, Álbum ou Ano.
3. Digite parte do nome/ano para reduzir as opções em tempo real.
4. Toque no resultado para aplicar o filtro imediatamente.
5. Repita nos demais filtros e crie a playlist com o conjunto encontrado.

## Validação
A alteração foi revisada estaticamente. Execute `testDebugUnitTest` e `assembleDebug` no Android Studio ou GitHub Actions e teste os menus em um aparelho, inclusive com listas longas e teclado aberto.


## Correção 1.4.2 — resultados imediatos e persistência dos filtros
- Estado de Artista, Álbum e Ano movido para `AuraApp` e guardado com `rememberSaveable`, evitando perda ao sair da aba Listas e voltar ou recriar a Activity.
- A tela de Listas agora apresenta imediatamente as músicas que correspondem aos filtros ativos.
- Tocar em uma música do resultado inicia sua reprodução.
- Adicionado botão **Limpar filtros**, que restaura Artista, Álbum e Ano para Todos.
- Mensagem explícita quando nenhum resultado corresponde à combinação escolhida.
