# AURA Music Player — Etapa 5

## Equalizador conectado

Esta etapa liga os efeitos nativos do Android à sessão de áudio do ExoPlayer no `AuraPlaybackService`. A tela Áudio envia comandos internos para o serviço e oferece presets Flat, Rock, Pop, Jazz, Clássico e Eletrônica, cinco controles de banda, reforço de graves e virtualizador.

## Como testar
1. Instale e abra o aplicativo em um aparelho Android 8.0 ou superior.
2. Conceda acesso à biblioteca e inicie uma música local.
3. Abra a aba **Áudio**.
4. Selecione um preset e altere as bandas, graves e ambiência.
5. Compare o som com o equalizador ligado e desligado.

## Limitações importantes
- Os efeitos `Equalizer`, `BassBoost` e `Virtualizer` são fornecidos pelo Android/fabricante e podem não existir ou ser limitados em certos aparelhos.
- A interface usa cinco bandas de controle e mapeia os ajustes para a quantidade de bandas que o efeito do dispositivo oferece.
- O equalizador depende de uma sessão de reprodução ativa.
- O ZIP inclui workflow do GitHub Actions, mas a compilação precisa ser confirmada no seu repositório. Não há APK validado nesta entrega.
