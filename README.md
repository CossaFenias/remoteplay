# RemotePlay-RS

**Diagnóstico e calibração M10.2** — Nos pacotes internos, abre **Diagnóstico** no Windows e **Engrenagem → Diagnóstico** no Android. Podes repetir o teste, verificar a resposta visual ao toque e exportar TXT ou JSON. A latência visual é uma estimativa. Consulta o [guia de ensaio](docs/COMPILACAO.md).

**HUD compacto M10.1** — Na transmissão interna, abre a engrenagem e escolhe **Visibilidade do HUD** para mover, personalizar ou ocultar os indicadores de captura, recepção e ping p95. Consulta o [guia de teste](docs/COMPILACAO.md). A validação em equipamento real está pendente.

**Monitores e janelas M9.2** — Nos pacotes internos abre **Controlos → Origem** no Windows. Escolhe o monitor ou a janela e confirma. Para permitir trocas no Android, autoriza o dispositivo e disponibiliza cada origem. Consulta o [guia de ensaio](docs/COMPILACAO.md) e o [relatório](docs/testing/0.1.0-dev.md).

**Qualidade adaptativa M9.1** — Na variante interna, abre a engrenagem e escolhe **Qualidade**. O Windows controla a permissão por dispositivo. A preferência inicial é 720p60 e a rede pode reduzir temporariamente a qualidade. Consulta o [guia de ensaio](docs/COMPILACAO.md) e a [validação parcial](docs/testing/0.1.0-dev.md).

**Modo Desktop M8.1** — A variante interna Android permite controlar o monitor principal com touchpad, toque absoluto e teclados. É preciso guardar o dispositivo no Windows e autorizar **Rato e teclas**. Consulta o [guia de utilização](docs/COMPILACAO.md) e o [relatório de validação](docs/testing/0.1.0-dev.md).

**Editor M7.1** — Durante a transmissão, abre a engrenagem e escolhe **Editor de comandos**. Edita o layout sobre o vídeo, guarda perfis por jogo e troca ficheiros JSON. Consulta o [guia de utilização e ensaio](docs/COMPILACAO.md) e o [relatório de validação](docs/testing/0.1.0-dev.md).

**Gamepad M6.1** — A variante interna permite usar comandos táteis Xbox e DualSense durante uma transmissão autorizada. A saída Xbox no PC depende de uma integração opcional experimental. Consulta o [guia de teste](docs/COMPILACAO.md) e as [limitações do controlador](docs/decisions/M6.1.md).

**USB M5.1** — As variantes internas permitem usar um cabo de dados e ADB autorizado com um PIN temporário. Para mudar de Wi-Fi para USB, confirma no Android. Consulta o [procedimento de ligação e recuperação](docs/COMPILACAO.md) e a [validação parcial](docs/testing/0.1.0-dev.md).

**Áudio M4.1** — As variantes Wi-Fi internas permitem transmitir todo o áudio da saída predefinida do Windows, mesmo com o padrão de vídeo. O Android regula o volume local. A reprodução no PC em simultâneo é opcional. Consulta as [instruções e limitações](docs/COMPILACAO.md) antes do ensaio físico.

[![Made with Slint](https://raw.githubusercontent.com/slint-ui/slint/master/logo/MadeWithSlint-logo-whitebg.png)](https://slint.dev)

Projeto de Cossa para uso pessoal, com repositório público. O objetivo é transmitir um monitor ou uma janela do Windows para o RemotePlay-RS Client em Android por Wi-Fi local ou USB, jogar com comandos táteis e utilizar rato e teclado no modo Desktop.

**Servidor M3.2** — O pacote interno Windows abre o servidor real por defeito. O arranque automático é opcional e começa desativado. Usa F1 para configurar a janela e a bandeja. Consulta o [guia da CLI e dos ensaios](docs/COMPILACAO.md) e o [relatório AT-M3.2](docs/testing/0.1.0-dev.md). Para a demonstração simulada usa `remoteplay.exe --demo`.

**Vídeo M3.1** — O [ensaio por Wi-Fi](docs/COMPILACAO.md) começa com um contador animado. No Windows, seleciona o monitor principal em **Controlos → Origem** para enviar o ecrã. Na M3.1 o perfil era H.264 a 720p60. A [validação física](docs/testing/0.1.0-dev.md) está pendente.

**Confiança e dados locais M2.3** — O modo Wi-Fi permite guardar um Android com aprovação explícita, definir seis permissões, escolher a política de retoma e revogar o acesso. Usa as [instruções da M2.3](docs/COMPILACAO.md) e instala as duas pontas desta etapa. Os testes usam dados sintéticos. Consulta o [relatório](docs/testing/0.1.0-dev.md) para os limites da validação.

**Wi-Fi M2.2** — A [variante de teste](docs/COMPILACAO.md) permite descobrir PCs, ler o QR e confirmar o acesso no Windows. Na M2.2, o modo Wi-Fi validava a ligação sem transmitir o ecrã. As demonstrações anteriores continuam separadas. Consulta o [estado dos testes](docs/testing/0.1.0-dev.md).

**Transporte M2.1** — O [núcleo Rust](docs/protocol/README.md) já troca mensagens de controlo, áudio, vídeo e comandos sintéticos em sockets locais. O [teste no Actions](https://github.com/CossaFenias/remoteplay/actions/runs/52845684837) usa duas pontas no mesmo runner. As demonstrações Windows e Android continuam independentes.

**Ponte Android** — M0.2 da versão `0.1.0-dev` com [build aprovado](https://github.com/CossaFenias/remoteplay/actions/runs/52784223719) e 2 000 ciclos no Galaxy A03 Core (ARMv7, Android 11). Falta validar em Android 5.0 nas duas ABIs. A [ponte Android](docs/decisions/M0.2.md) liga Kotlin ao núcleo Rust e permite testar a criação e a libertação de buffers. Os APKs de desenvolvimento são separados por ABI e o teste físico usa instrumentação.

**Demonstração Android M1.2** — A variante interna de [RemotePlay-RS Client](https://github.com/CossaFenias/remoteplay/actions/runs/52840294501) tem instalação independente. Escolhe `android-visual-armeabi-v7a` para o Galaxy A03 Core testado ou `android-visual-arm64-v8a` num Android ARM64 compatível. Segue o [guia de instalação](docs/COMPILACAO.md) e consulta as [29 comparações com o Figma](docs/testing/M1.2.md). O tutorial pode ser ignorado. Toca no logótipo para configurar a demonstração. As ligações e a sessão são simuladas.

**Demonstração Windows M1.1** — Abre o [build do protótipo](https://github.com/CossaFenias/remoteplay/actions/runs/52791403639), escolhe `windows-visual-demo`, extrai o ZIP e abre `remoteplay.exe`. Usa F1 para preferências, F6 para simular um pedido de ligação e F10 para sair. A demonstração funciona offline com dados fictícios. Consulta as [17 comparações com o Figma](docs/testing/M1.1.md) e as limitações visuais.

O repositório indicado é [CossaFenias/remoteplay](https://github.com/CossaFenias/remoteplay). Não foi escolhida uma licença de código aberto.

## Compilação exclusiva no GitHub Actions

Consulta o [guia de compilação e releases](docs/COMPILACAO.md). Cada push de ramo executa apenas [verificações leves](.github/workflows/checks.yml). O [build manual](.github/workflows/build.yml) prepara artefactos de teste. A publicação automática por tag está prevista para M12.2. Escolhe só o pacote necessário para cada dispositivo. Downloads locais superiores a 100 MB exigem autorização prévia.

## Auditoria visual M0.0

Abre a [galeria local](docs/design/gallery.html) para consultar 46 referências de Windows, Android e tablet. O [relatório](docs/design/AUDIT.md) distingue medições, estimativas e alterações intencionais. Consulta a [etapa M0.0](docs/prompts/tasks/M0.0.md) antes de rever o desenho.

## Por onde começar

1. Lê as [instruções dos agentes](AGENTS.md) e o [guia mestre](docs/prompts/README.md).
2. Consulta o [roteiro](docs/ROADMAP.md) e o [progresso](PROGRESS.md).
3. Consulta o [relatório da versão](docs/testing/0.1.0-dev.md) para distinguir a validação remota dos testes físicos.

## Referências

- [Requisitos e rastreabilidade](docs/REQUIREMENTS.md)
- [Arquitetura](docs/architecture/README.md) e [protocolo](docs/protocol/README.md)
- [Catálogo visual](docs/design/README.md) e [decisões](docs/decisions/README.md)
- [Plano de qualidade](docs/testing/README.md) e [modelo de relatório](docs/testing/REPORT.md)
- [Distribuição](docs/prompts/07_distribuicao.md) e [histórico de alterações](CHANGELOG.md)

### Identidade

| Plataforma | Produto | Identificador |
|---|---|---|
| Windows 10+ x64 | RemotePlay-RS Server | `remoteplay.exe` |
| Android 5.0+ | RemotePlay-RS Client | `com.cossa.remoteplay` |

Usa SemVer e canais Development, Beta e Stable. Os dois APKs destinam-se a ARMv7 e ARM64. A instalação e a utilização devem funcionar offline.
