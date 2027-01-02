# Progresso do RemotePlay-RS

Versão `0.1.0-dev` em desenvolvimento. M0.1 validada no GitHub Actions. M0.2 implementada e testada no Galaxy A03 Core. Falta concluir a matriz física do AT-M0.2. M1.1 com protótipo Windows em Slint e comparação das 17 referências da M0.0. M1.2 com cliente Compose e comparação das 29 referências Android. A fidelidade às camadas originais continua por confirmar.

- [x] DOC — decisões Q1–Q306 e Q49.1–49.2, prompts, arquitetura e plano de testes.
- [x] DOC — [Política de compilação remota e releases](docs/COMPILACAO.md) registada.
- [ ] AT-DOC — revisão contínua das regras dos agentes durante a execução.

## Auditoria visual

- [x] [M0.0 · Auditoria dos estados observados](docs/prompts/tasks/M0.0.md) — [relatório](docs/design/AUDIT.md) e [galeria](docs/design/gallery.html).
- [ ] Confirmar camadas de origem, SVGs, tipografia, cores e movimento. Verificar rotas sem referência direta e concluir os testes físicos.

## Implementação

M10.2 em validação parcial. Sondagens autenticadas, recomendação de perfil, teste de toque, contadores e exportação local. Faltam a comparação com vídeo externo e a validação dos componentes em equipamento físico.

M10.1 em validação parcial. HUD compacto nos pacotes internos com FPS de captura e recepção, ping p95 e preferências locais. Faltam a medição física em Wi-Fi e USB, o arrasto e a revisão visual em dispositivos reais.

M9.2 em validação parcial. Selecção sincronizada de monitor ou janela nos pacotes internos. Faltam a medição até ao primeiro quadro, o isolamento com sobreposição real, remoção física, cursor e DPI.

M9.1 em validação parcial. A variante interna distingue perfil pretendido e aplicado. Faltam os ensaios físicos de adaptação, do limite de 2 s, dos codificadores e da fidelidade visual.

M8.1 em validação parcial. O modo Desktop requer imagem e permissão de rato e teclas no Windows. Faltam testes físicos de coordenadas, teclado, perda de foco, restauro de sobreposições, mudança de modo e neutralização.

M7.1 em validação parcial. O editor Android permite guardar perfis locais e pré-visualizar ajustes durante a sessão. Faltam ensaios físicos com vídeo, comandos, rotação e selector de documentos, além da revisão visual integral.

M6.1 em validação parcial. Os comandos usam a sobreposição do vídeo e um canal separado. Faltam ensaios físicos de multitoque, saída Xbox, neutralização, latência e revisão integral dos ecrãs. A integração Windows é experimental e depende de software externo descontinuado.

M5.1 em validação parcial. O ADB local respondeu sem um Android ligado. O túnel, o emparelhamento e as mudanças de transporte precisam de confirmação em equipamento físico.

M4.1 em validação parcial. O áudio Wi-Fi dispõe de captura WASAPI, Opus, reprodução Android e estimativa do desvio audiovisual. A confirmação física do som, das chamadas e do restauro do PC permanece pendente.

M3.2 em validação parcial. A variante interna Windows abre o servidor real por defeito. A simulação continua disponível com `--demo`. A validação física da bandeja, energia e Android permanece pendente.

M3.1 em validação parcial nas variantes Wi-Fi. O primeiro ensaio usa um padrão animado. A partilha do monitor principal exige seleção no Windows. O Galaxy continua indisponível para confirmar a reprodução física.

M2.3 implementada nas variantes internas, com validação parcial. O [relatório](docs/testing/0.1.0-dev.md) distingue os ensaios automatizados das verificações físicas por realizar. O Galaxy continua indisponível.

M2.2 implementada nas variantes internas de Wi-Fi. O emparelhamento e a descoberta passaram no ensaio local do runner. A validação física continua pendente. As variantes visuais da M1 continuam simuladas.

M1.2 implementada na variante interna `com.cossa.remoteplay.visual`. Os dois builds ARM e o teste visual passaram. O ensaio físico no Galaxy A03 Core cobriu os três idiomas e os dois temas. Falta completar a matriz de equipamento.

Atualiza ao concluir cada tarefa. Assinala apenas tarefas validadas. Regista em baixo as parciais e bloqueadas com testes por realizar.

- [x] [M0.1 · Estrutura e compilação remota](docs/prompts/tasks/M0.1.md)
- [ ] [M0.2 · Ponte Android](docs/prompts/tasks/M0.2.md)
- [ ] [M1.1 · Catálogo e servidor visual](docs/prompts/tasks/M1.1.md)
- [ ] [M1.2 · Cliente visual](docs/prompts/tasks/M1.2.md)
- [x] [M2.1 · Contrato e transporte local](docs/prompts/tasks/M2.1.md)
- [ ] [M2.2 · Ligação Wi-Fi](docs/prompts/tasks/M2.2.md)
- [ ] [M2.3 · Confiança e dados locais](docs/prompts/tasks/M2.3.md)
- [ ] [M3.1 · Primeiro vídeo real](docs/prompts/tasks/M3.1.md)
- [ ] [M3.2 · Servidor operacional e CLI](docs/prompts/tasks/M3.2.md)
- [ ] [M4.1 · Áudio sincronizado](docs/prompts/tasks/M4.1.md)
- [ ] [M5.1 · USB e continuidade](docs/prompts/tasks/M5.1.md)
- [ ] [M6.1 · Gamepad virtual](docs/prompts/tasks/M6.1.md)
- [ ] [M7.1 · Editor de layouts](docs/prompts/tasks/M7.1.md)
- [ ] [M8.1 · Modo Desktop](docs/prompts/tasks/M8.1.md)
- [ ] [M9.1 · Qualidade adaptativa](docs/prompts/tasks/M9.1.md)
- [ ] [M9.2 · Monitores e janelas](docs/prompts/tasks/M9.2.md)
- [ ] [M10.1 · HUD compacto](docs/prompts/tasks/M10.1.md)
- [ ] [M10.2 · Diagnóstico e calibração](docs/prompts/tasks/M10.2.md)
- [ ] [M11.1 · Recursos no Galaxy A03 Core](docs/prompts/tasks/M11.1.md)
- [ ] [M11.2 · Energia e ciclo de vida](docs/prompts/tasks/M11.2.md)
- [ ] [M12.1 · Qualificação da versão](docs/prompts/tasks/M12.1.md)
- [ ] [M12.2 · Pacotes e release automática](docs/prompts/tasks/M12.2.md)

## Registo de execução

| Tarefa | Estado | Implementação | Testes e evidências | Limitações |
|---|---|---|---|---|
| DOC | Documentação preparada | [Roteiro](docs/ROADMAP.md) | [Requisitos](docs/REQUIREMENTS.md) | Funcionalidades por implementar |
| M0.1 | Validada no commit `666639f` | [Estrutura e decisões](docs/decisions/M0.1.md) | [AT-M0.1](docs/testing/0.1.0-dev.md) · [push](https://github.com/CossaFenias/remoteplay/actions/runs/52781564762) e [build manual sem cache](https://github.com/CossaFenias/remoteplay/actions/runs/52781696014) aprovados | Sem JNI, interface ou release |
| M0.2 | Validação parcial | [Ponte Kotlin/JNI e Compose Runtime](docs/decisions/M0.2.md) | [Build `f240354`](https://github.com/CossaFenias/remoteplay/actions/runs/52784223719) aprovado. [AT-M0.2](docs/testing/0.1.0-dev.md) com 2 000 ciclos no Galaxy A03 Core, ARMv7, API 30 | Falta instalar e testar na API 21 em ARMv7 e ARM64 |
| M1.1 | Validação parcial | [Catálogo e demonstração Slint](docs/decisions/M1.1.md) | [Build completo](https://github.com/CossaFenias/remoteplay/actions/runs/52790268270) e [teste Windows `63317b2`](https://github.com/CossaFenias/remoteplay/actions/runs/52791403639) · [AT-M1.1](docs/testing/M1.1.md) com 17 comparações, 96 retângulos e 30 variantes | Faltam SVG e cores originais, confirmação da tipografia e do movimento e validação em Windows 10. Sessões simuladas. |
| M1.2 | Validação parcial | [Cliente visual e editor](docs/decisions/M1.2.md) | [Build completo `8236263`](https://github.com/CossaFenias/remoteplay/actions/runs/52840294501) aprovado · [AT-M1.2](docs/testing/M1.2.md) com 29 comparações, 154 medições, 24 variantes e navegação física em ARMv7, API 30 | Faltam tablet físico, ARM64, API 21, rotação de 180°, acessibilidade assistida e recursos originais. Sem transmissão real. |
| M2.1 | Validada com dados sintéticos | [Contrato e canais](docs/protocol/README.md) · [decisão](docs/decisions/M2.1.md) | [AT-M2.1](docs/testing/0.1.0-dev.md) no commit `9e047ad` · [8 testes e 96,67% de cobertura](https://github.com/CossaFenias/remoteplay/actions/runs/52845684837) · [Windows e Android](https://github.com/CossaFenias/remoteplay/actions/runs/52845704194) aprovados | Sockets locais com chaves de teste. Sem emparelhamento, tráfego Wi-Fi físico ou captura real. |
| M2.2 | Validação parcial | [Wi-Fi e autorização](docs/decisions/M2.2.md) | [AT-M2.2](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53022190729) · [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53022578516) · [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53022857883) aprovados | O ADB deixou de detetar o Galaxy. Faltam a câmara real, as redes e hotspots físicos, a matriz de dispositivos e a confirmação visual por quadro. |
| M2.3 | Validação parcial | [Confiança e dados locais](docs/decisions/M2.3.md) | [AT-M2.3](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53026946828) e [Windows e Android](https://github.com/CossaFenias/remoteplay/actions/runs/53027043210) aprovados no commit `3d4dcfb` | Faltam validação física, atalhos globais em sessão interativa, paridade visual integral e integração de Não Incomodar. |
| M3.1 | Validação parcial | [Primeiro vídeo por Wi-Fi](docs/decisions/M3.1.md) | [AT-M3.1](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53138481423) em `021bab1` e [Windows e Android](https://github.com/CossaFenias/remoteplay/actions/runs/53139134900) em `2f80624` aprovados | Falta confirmar WGC, DXGI, GPU, imagem no Android físico, desempenho e fidelidade integral. |
| M3.2 | Validação parcial | [Servidor e CLI](docs/decisions/M3.2.md) | [AT-M3.2](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53169233255) e [Windows e Android](https://github.com/CossaFenias/remoteplay/actions/runs/53169218814) aprovados em `6670c49` | Faltam testes físicos de bandeja, energia, arranque, rede e Android e a confirmação visual integral. |
| M4.1 | Validação parcial | [Áudio sincronizado](docs/decisions/M4.1.md) | [AT-M4.1](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53171885091) e [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53171871389) em `69c08f7` e [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53172758200) em `dfbab3f` aprovados | Faltam medição A/V física, chamadas, rotas, volume, restauro, segundo plano e validação visual integral. |
| M5.1 | Validação parcial | [USB e continuidade](docs/decisions/M5.1.md) | [AT-M5.1](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53175521043) e [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53175507975) em `23bcf38` e [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53176152802) em `9b809b0` aprovados | Faltam ensaio físico do túnel, remoção do cabo, recuperação, desempenho e validação visual integral. |
| M6.1 | Validação parcial | [Gamepad virtual](docs/decisions/M6.1.md) | [AT-M6.1](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53259378736) e [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53259367392/job/164934617919) em `8b3a8e9` e [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53259686658) em `3959acb` aprovados | Faltam validação do controlador, testes em equipamento real, latência e revisão visual integral. |
| M7.1 | Validação parcial | [Editor de layouts](docs/decisions/M7.1.md) | [AT-M7.1](docs/testing/0.1.0-dev.md) · [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53261659227) aprovado em `9a03b1c` com 84 medições do editor | Faltam vídeo e neutralização em equipamento real, selector de documentos, rotação e revisão visual integral. |
| M8.1 | Validação parcial | [Modo Desktop](docs/decisions/M8.1.md) | [AT-M8.1](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53263607675) e [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53263596976) em `6dd6d3f` e [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53264809741) em `9d74886` aprovados | Faltam ensaios físicos do cursor, teclados, permissões, gestos e revisão visual integral. |
| M9.1 | Validação parcial | [Qualidade adaptativa](docs/decisions/M9.1.md) | [AT-M9.1](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53290769018) em `f0cd53f`, [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53290886842) em `ed50f8c` e [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53291446720) em `78cf034` aprovados | Faltam medição de 2 s até à apresentação, GPU, descodificação e recuperação física em Wi-Fi e USB. |
| M9.2 | Validação parcial | [Monitores e janelas](docs/decisions/M9.2.md) | [AT-M9.2](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53293013498) em `380bb86` e [Windows e Android](https://github.com/CossaFenias/remoteplay/actions/runs/53293547932) em `3af4990` aprovados | Faltam ensaios físicos de troca até 1 s, remoção do monitor, isolamento da janela, cursor e escala. |
| M10.1 | Validação parcial | [HUD compacto](docs/decisions/M10.1.md) | [AT-M10.1](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53334179197) e [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53334174902) em `72799b9` e [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53334745021) em `a32e452` aprovados | Faltam medições físicas de FPS e RTT, cadência, arrasto, rotação e legibilidade sobre vídeo real. |
| M10.2 | Validação parcial | [Diagnóstico e calibração](docs/decisions/M10.2.md) | [AT-M10.2](docs/testing/0.1.0-dev.md) · [Rust](https://github.com/CossaFenias/remoteplay/actions/runs/53337484890) e [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53337480760) em `9d1c514` e [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53337699573) em `f3d9b49` aprovados | Faltam câmara externa, teste físico por componente, Wi-Fi, USB e exportação no dispositivo. |
