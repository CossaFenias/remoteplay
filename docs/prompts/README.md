# RemotePlay-RS · Guia de desenvolvimento

Objetivo confirmado — transmitir o ecrã do Windows para Android com Rust como tecnologia principal e reproduzir primeiro o [protótipo Figma](https://www.figma.com/proto/yBGD617Nv4kcDBGaOYYEkw/RemptePlay-Prototype?node-id=2-13&p=f&scaling=min-zoom&content-scaling=fixed&page-id=0%3A1&starting-point-node-id=2%3A13&show-proto-sidebar=1).

## Compilação remota obrigatória (301–306)

Segue o [guia de compilação](../COMPILACAO.md) para [CossaFenias/remoteplay](https://github.com/CossaFenias/remoteplay). Em M0.1 prepara verificações leves por push de ramo e builds manuais remotos. Em M12.2 completa o fluxo de tags de versão com build e release automática dos pacotes individuais após validação. Não descarregues artefactos automaticamente. Pede autorização prévia para downloads locais superiores a 100 MB.

## Referência obrigatória M0.0

Consulta a [auditoria](tasks/M0.0.md), a [galeria](../design/gallery.html) e as [exceções](../design/VISUAL_ACCEPTANCE.md) antes de desenvolver interfaces. Mantém os tokens centralizados em docs/design/tokens.json e identifica estimativas. A documentação da referência precede a compilação.

## Prompt mestre

> Atua como engenheiro responsável pelo RemotePlay-RS. Executa apenas a tarefa Mx.y solicitada. Segue AGENTS.md, consulta PROGRESS.md e o roteiro. Abre o prompt da tarefa e os respetivos componentes. Implementa, verifica, revê e regista a entrega. Distingue simulação de validação em equipamento real. Compila exclusivamente no GitHub Actions em runners alojados pelo GitHub. Aguarda autorização explícita para commit e push.

Quando o desenvolvimento for solicitado, usa “Executa o prompt mestre de docs/prompts/README.md para a tarefa M0.1”. O [roteiro](../ROADMAP.md) define a sequência M0–M12. Os documentos 00–07 são referências por componente, reutilizadas ao longo das tarefas.

**Objetivo** — entregar a tarefa selecionada sem antecipar outros marcos.

**Contexto** — [requisitos](../REQUIREMENTS.md) e [decisões](../decisions/README.md).

**Dependências** — [progresso](../../PROGRESS.md) e pré-requisitos da tarefa.

**Ficheiros a criar ou modificar** — caminhos da tarefa, progresso e relatório afetado.

**Restrições técnicas** — [AGENTS.md](../../AGENTS.md) e [arquitetura](../architecture/README.md).

**Critérios de aceitação** — demonstra o resultado do roteiro com evidências por requisito.

**Testes obrigatórios** — aplica o [plano de testes](../testing/README.md) e o caso AT correspondente.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — alterações, caminhos, decisões, testes, revisão, limitações e tarefa seguinte.

| Etapa | Resultado verificável |
|---|---|
| [00 · Figma](00_figma.md) | Dois fluxos navegáveis com dados simulados e comparação visual |
| [01 · Sessão](01_sessao.md) | Núcleo Rust e contrato testável |
| [02 · Ligação](02_ligacao.md) | Dispositivos emparelhados e troca de mensagens |
| [03 · Windows](03_windows.md) | Captura e codificação no PC |
| [04 · Android](04_android.md) | Reprodução no dispositivo |
| [05 · Comandos](05_comandos.md) | Gamepad virtual e multitoque |
| [06 · Validação](06_validacao.md) | Builds e relatório de testes reais |
| [07 · Distribuição](07_distribuicao.md) | Instaladores Windows x64 e APKs por ABI via GitHub Actions |

## Decisões confirmadas para a primeira versão

- Núcleo partilhado e servidor Windows em Rust. Interface Android em Kotlin e Jetpack Compose. Usa JNI nos caminhos críticos e Slint na interface Windows.
- Rede local por Wi-Fi e ligação USB. Segue o Figma com QR para Wi-Fi e PIN para USB via ADB. Implementa e testa ambos.
- Vídeo, áudio do sistema e comandos virtuais para jogos são obrigatórios. Inclui os três no contrato desde a etapa 01. Negocia automaticamente H.264 ou H.265/HEVC. Usa Opus estéreo a 48 kHz e 128 kbps com buffer adaptativo.
- Prioriza baixa latência. Inicia a primeira sessão real em Performance 720p60 e respeita escolhas posteriores. Na demo conserva Balanced 1080p60 selecionado como no Figma. Na versão real oferece 720p30, 720p60, 1080p30, 1080p60 e 1440p60 conforme as capacidades. A meta de latência visual PC → Android é inferior a 40 ms.

- Versões mínimas obrigatórias em todas as etapas, incluindo emparelhamento e comandos, são Windows 10 e Android 5.0 (API 21, minSdk 21) em ARMv7 (armeabi-v7a) e ARM64 (arm64-v8a). Verifica as dependências nestas versões e prevê alternativas para APIs mais recentes.
- Permite escolher o monitor Windows a transmitir e trocá-lo durante a sessão.
- Inclui layouts táteis Xbox e PlayStation. Permite mover, redimensionar e ajustar a transparência de cada botão. Os analógicos começam fixos. No modo flutuante cada um nasce no ponto de toque da respetiva zona do ecrã Android (50/50 por defeito, divisão ajustável).

Verifica a compatibilidade das bibliotecas nas fontes oficiais ao executar cada etapa.

## Âmbito e equipamento de referência

Inclui captura de um monitor ou janela, áudio do sistema, rato, teclado e comandos táteis Xbox Series X/S e DualSense com emulação Xbox. Permite alternar entre Desktop e Gamepad durante a sessão. Reserva microfone do Android, giroscópio e comandos físicos Bluetooth/USB para uma versão posterior. Quando houver comando físico, torna configurável a visibilidade dos virtuais.

PC observado em desenvolvimento, sem medições de streaming — Windows 11 Home Single Language build 26300, Intel Core i3-1115G4 a 3 GHz, Intel UHD Graphics, 7,79 GiB de RAM visível, 1920 × 1080 a 60 Hz. Adaptador Intel Wi-Fi 6 AX201 160 MHz ligado por 802.11n em 2,4 GHz a 72,2 Mbps. Mede o débito útil separadamente. Este PC não substitui testes em Windows 10.

Antes de implementar as interfaces em M1, valida no GitHub Actions uma compilação mínima com Compose, JNI e Rust em API 21. Consulta [AndroidX](https://developer.android.com/jetpack/androidx/versions) e [ABIs do NDK](https://developer.android.com/ndk/guides/abis). Fixa versões compatíveis de toda a árvore de dependências. Regista conflitos sem aumentar o mínimo silenciosamente.

## Decisões 49–84

O Samsung Galaxy A03 Core é o dispositivo de referência. Confirma versão do sistema, ABIs expostas e descodificadores no aparelho. Valida separadamente Android 5.0 e ambas as arquiteturas.

Instalação e utilização integralmente offline, sem telemetria externa. Uma sessão Android por vez. O primeiro emparelhamento Wi-Fi exige QR e confirmação no PC. A descoberta serve para apresentar servidores e reencontrar os autorizados. Por USB usa ADB e PIN, sem confirmação adicional da aplicação no PC. Segue as etapas 01–04 para permissões, reconexão, privacidade e histórico.

## Decisões 85–140

- Windows (85–110). Entrega instalador e versão portátil. Executa na sessão do utilizador, sem serviço permanente. O servidor fica à espera ao abrir. O arranque com o Windows é opcional e começa desativado. A etapa 03 especifica janela, bandeja e gestão de recursos.
- Interface (111–117). Reproduz o Figma responsivamente. Inicia em inglês e tema escuro, oferece PT-PT, PT-BR e tema claro. Exclui os elementos de demonstração das versões finais.
- Android (118–140). Aplica as etapas 04 e 05 para orientação, tutorial, ligação rápida, menus e gestos. Sem Picture-in-Picture nem atalhos personalizados para ações gerais. Preserva os controlos específicos aprovados para alternar modos, abrir definições e restaurar sobreposições.
- A etapa 06 verifica os requisitos nas duas distribuições e no Android. Mantém as preferências do utilizador entre execuções.

## Decisões 141–190

- HUD compacto visível por defeito, sem variante expandida. Mantém gráficos e análise detalhada no painel de diagnóstico fora da transmissão. As etapas 01 a 04 definem as métricas, testes, exportação e retenção.
- Preserva os cinco perfis selecionáveis. Reserva 480p30 para contingência automática. Em Gamepad privilegia baixa latência por defeito. Mede o consumo real no Galaxy A03 Core antes de fixar o orçamento de memória.
- A etapa 04 rege bateria, proteção térmica e segundo plano. Aquecimento significativo gera apenas aviso. Estado crítico comunicado pelo sistema pausa a sessão. A etapa 06 verifica estas transições e as interações com permissões e pausas.

## Arquitetura e convenções (191–245)

Aplica estas decisões desde a etapa 00. Organiza um monorepo com Cargo Workspace e Android Gradle integrado. Cria os componentes à medida que forem usados.

~~~text
Cargo.toml  Cargo.lock  rust-toolchain.toml  README.md  AGENTS.md  CHANGELOG.md
apps/{windows,android}
crates/{core,protocol,transport,pairing,capture,video,audio,input,diagnostics,android-jni,platform-windows}
assets/{icons,fonts,translations}
configs/  scripts/  tests/  benchmarks/  packaging/
docs/{prompts,architecture,protocol,design,testing,decisions}
.github/workflows/
~~~

Fixa uma versão específica de Rust Stable, usa dependências maduras, mantidas e com licenças compatíveis. Versiona os ficheiros de bloqueio e valida atualizações controladas. Restringe unsafe a integrações nativas indispensáveis, isoladas em APIs seguras com invariantes documentadas e testes. Escreve código e documentação técnica em inglês. Documenta APIs públicas, decisões complexas e integrações. Mantém prompts e guias de desenvolvimento em português.

Kotlin gere ciclo de vida, serviços, notificações, definições locais, bateria e temperatura. Adia o emulador x86_64. Implementa Windows Graphics Capture e DXGI com seleção automática e escolha manual avançada.

## Qualidade, identidade e execução (246–300)

Segue o [plano de aceitação](../testing/README.md). Em condições adequadas, exige pelo menos 58 FPS médios nos perfis de 60 FPS, latência visual mediana inferior a 40 ms e p95 inferior a 60 ms. Verifica a interface com tolerância de 2 px lógicos e a paleta original do Figma. Mede os orçamentos de memória e consumo em repouso antes de estabelecer limites.

RemotePlay-RS Server e RemotePlay-RS Client são aplicações de Cossa para uso pessoal com repositório público e sem licença aberta. Usa remoteplay.exe, com.cossa.remoteplay e SemVer desde 0.1.0-dev. Mantém documentação de execução e rastreabilidade conforme [AGENTS.md](../../AGENTS.md). A fase 300 B entrega apenas a documentação.
