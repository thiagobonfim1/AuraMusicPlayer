# Etapa 10 — Gestão avançada da fila

Versão do app: 1.3.0 (versionCode 4)

## Recursos
- Aba dedicada **Fila** na navegação principal.
- Exibe título, artista, capa e destaque da faixa atual.
- Tocar qualquer faixa diretamente da fila.
- Ação **Tocar a seguir** para reposicionar uma faixa depois da faixa atual.
- Mover faixas para cima/baixo com controles explícitos.
- Remover uma faixa ou limpar toda a fila.
- Alternar reprodução aleatória e os modos de repetição: desligado, fila e faixa.
- Persistência da ordem (inclusive repetições), índice atual, posição, shuffle e repeat no armazenamento local.
- Ações de fila usam o mesmo MediaController/MediaSession, mantendo a integração com o serviço e controles externos.

## Observações
- A reorganização nesta versão usa botões de mover para cima/baixo, em vez de gesto de arrastar. Isso oferece operação previsível e acessível sem adicionar dependência externa de drag-and-drop.
- A fila só pode ser restaurada para faixas que ainda estejam disponíveis na biblioteca e cujos IDs permaneçam válidos.
- Ações de reordenação, remoção e limpeza são refletidas no snapshot persistido por meio dos eventos do Player.

## Testes manuais
1. Inicie uma fila com pelo menos quatro músicas.
2. Abra a aba Fila e confirme a faixa atual destacada.
3. Mova uma música para cima e para baixo; confirme a ordem.
4. Use Tocar a seguir e confirme que ela passa a ser a próxima.
5. Remova uma música e depois limpe a fila.
6. Teste aleatório e os três estados de repetição.
7. Feche e abra o app; confirme que fila, índice e modos foram restaurados, desde que os arquivos continuem acessíveis.
8. Faça os mesmos testes com o widget e Android Auto para confirmar que os controles externos continuam sincronizados.
