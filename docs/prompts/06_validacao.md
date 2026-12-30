# 06 · Validação de ponta a ponta

Atua como responsável de qualidade. Lê o README, o mapa visual e o contrato. Prepara instruções reproduzíveis para compilar exclusivamente no GitHub Actions o executável Windows e os APKs de teste por arquitetura a partir de uma instalação limpa. Regista versões, arquitetura, dependências, comandos e caminhos dos artefactos.

1. Nos runners alojados pelo GitHub executa formatação, Clippy e testes do workspace, testes Android e compilação das duas variantes. Confirma que a versão real não contém credenciais fixas ou sessões simuladas.
2. Cruza cada transporte ativo com os cinco perfis, registando capacidade, perfil aplicado e motivo de qualquer redução. Usa cena com movimento durante dez minutos e inclui texto pequeno para avaliar legibilidade.
3. Mede FPS de captura, codificação, receção e apresentação, perdas, bitrate, memória e RTT p50/p95. Para latência visual filma os dois ecrãs juntos com um contador em movimento. Indica frequência da câmara e incerteza. Se só houver RTT, deixa a latência visual por medir.
4. Repete emparelhamento, interrupção, reconexão e paragem. Confirma ausência de transmissão após revogação. Compara os estados reais com o mapa do Figma em inglês, PT-PT e PT-BR, incluindo alto contraste.

5. Testa áudio sincronizado e multitoque durante movimento intenso em 720p60 nos dois transportes. Mede a latência de toque até à reação no ecrã, p50 e p95, e verifica retorno ao neutro após interrupção.

Aplica docs/testing/README.md, incluindo 80% de cobertura unitária do núcleo Rust, 50 ciclos, ensaio de 1 h e mais 4 h antes de Stable. Os ensaios de dez minutos por perfil são complementares. Usa docs/testing/REPORT.md para entregar um relatório Markdown por versão com cenário, equipamento, resultado esperado, medição, evidência e estado aprovado, falhou ou pendente. Corrige regressões reproduzíveis e repete os testes afetados. Se faltar hardware, identifica exatamente os cenários em falta.


## Casos obrigatórios da primeira versão

- Executa a sessão completa em Windows 10 e Android 5.0 (API 21, ARMv7) por Wi-Fi e USB. Regista a compilação Windows, o modelo Android e as versões do controlador e do APK.
- Usa dois monitores de proporções distintas. Troca durante o jogo, confirma a origem nos dois lados e desliga o monitor ativo. Verifica ausência de imagens de outra origem sem seleção, continuidade do áudio e recuperação sem emparelhar novamente.
- Valida Xbox e PlayStation por posição e ação no jogo. Regista separadamente qual dispositivo virtual o Windows reconheceu. Move e redimensiona um botão, altera a transparência e verifica a área sensível, persistência independente, cancelamento e reposição.
- Numa instalação limpa confirma o modo fixo. Ativa o flutuante e inicia gestos nos cantos e junto ao centro. Cruza os dois dedos pela linha central enquanto um terceiro prime um botão. Liberta um analógico e confirma que o outro continua ativo. Testa toques sobre os botões e perda de foco. Regressa ao modo fixo e verifica as posições guardadas.

## Testes adicionais

- Compara a latência visual PC → Android com a meta inferior a 40 ms. Reporta mediana e p95 separadamente do RTT e do tempo de resposta ao toque. Compara USB com a rede de referência. Regista limitações de medição.
- Verifica H.264 e HEVC, indisponibilidade de HEVC, codificação Intel/AMD/NVIDIA e aviso de CPU. Testa congestionamento e recuperação gradual nos modos automático e manual.
- Testa captura isolada de janela, cursor, três modos de imagem e precisão do rato nas margens. Verifica áudio apenas no Android e simultâneo, volume local, chamada e segundo plano.
- Testa perfis JSON, editor com vídeo ativo, analógicos em modos mistos, divisão assimétrica, arrasto entre botões, gatilhos e teclado completo. Confirma ausência de vibração e emulação Xbox em ambos os layouts.

## Matriz de aceitação das decisões 49–84

- Instala e inicia offline em ARMv7 e ARM64. Regista no Samsung Galaxy A03 Core a versão Android, ABI usada, codec, FPS e memória. Distingue os resultados do aparelho dos testes no Android mínimo.
- Testa descoberta automática desligada e pesquisa manual, QR renovado ao fim de 120 s, recusa no Windows, PIN USB, ADB ausente e ambos os hotspots. Verifica diagnóstico automático e manual sem internet.
- Simula segundo Android, recusa de troca para USB, remoção do cabo com e sem Wi-Fi autorizado, expiração aos 30 s e cancelamento. Verifica continuidade das preferências e ausência de comandos presos ao alternar Desktop/Gamepad.
- Testa cada permissão isoladamente, confiança opcional, reconexão sujeita a confirmação, revogação, atalho de emergência e bloqueios dos dois lados. Confirma que a retoma não reativa recursos proibidos.
- Verifica PIN local e biometria disponível, restauração de Não Incomodar, campos do histórico, ausência de telemetria externa e limpeza seletiva sem perda de categorias não selecionadas.

## Verificação das decisões 85–140

- Instala e executa offline as versões instalada e portátil. Verifica primeira abertura, autoarranque opcional na bandeja, minimização na barra de tarefas, X com escolha persistente, saída completa e recuperação da janela após remoção do monitor.
- Compara os cinco campos da vista de sessão e todas as ações da janela e bandeja. Testa notificações por categoria, pausa do anfitrião com o menu Android aberto e retoma autorizada. Confirma ausência de captura em espera, libertação dos pedidos de energia e aviso sob sobrecarga.
- Confere inglês e tema escuro na primeira abertura, tema claro, traduções, ausência de elementos de demonstração nas distribuições, tutorial ignorável, computador recente, ligação rápida sem início automático e resumo opcional.
- Em telefone e tablet testa menus nas duas orientações, transmissão em paisagem com rotação de 180°, recortes, modo imersivo, Voltar, Home e retorno sem Picture-in-Picture. Verifica persistência do modo e ausência de comandos indevidos ao abrir o menu, ocultar, restaurar ou desbloquear sobreposições.

## Verificação das decisões 141–190

- Valida HUD compacto, personalização, ocultação independente, aviso discreto, intervalos extremos e p95 com amostras conhecidas. Compara a estimativa de latência com a filmagem e regista o erro. Verifica ausência de gráficos e HUD expandido durante a transmissão.
- Executa verificação rápida, teste completo, calibração inicial e repetição. Simula falhas por componente. Confere relatórios TXT/JSON, remoção de dados sensíveis e limpeza aos 30 dias com relógio de teste.
- No Galaxy A03 Core mede memória em repouso, sessão prolongada, modo leve e reconexões. Regista picos e crescimento antes de propor orçamento. Testa software, redução a 720p30, nova tentativa e 480p30 exclusivamente automático.
- Simula níveis de bateria, carregamento, aquecimento, estado crítico e recuperação sem aquecer fisicamente o aparelho. Confirma aviso sem redução térmica no estado elevado, pausa no crítico e respeito por pausas simultâneas. Verifica brilho local, ecrã ligado e libertação dos ajustes.
- Testa prazo configurado em segundo plano, notificação e quatro ações, remoção dos recentes e perda do processo por memória. Distingue eventos observados no aparelho de cenários simulados. Confirma libertação das entradas e dos recursos.

## Arquitetura e entrega (191–245)

Confere Rust Stable fixado, compilações com dependências bloqueadas, documentação das fronteiras nativas e compatibilidade Compose API 21. Testa CLI e Slint sobre o mesmo motor, falha fatal da interface, tráfego prioritário, perda de vídeo, buffer de áudio adaptativo, compatibilidade de protocolo e migração de TOML e SQLite. Confere exportação sem credenciais nem autorizações. Entrega à etapa 07 resultados por plataforma, distinguindo medições reais e simulações.

## Regressão visual

Usa o [plano visual](../design/VISUAL_ACCEPTANCE.md) e as referências M0.0. Regista a geometria, a comparação automática e a revisão humana por quadro. Não substituas referências automaticamente.

## Contrato de execução

**Objetivo** — Medir qualidade e identificar regressões.

**Contexto** — consulta o [registo de requisitos](../REQUIREMENTS.md) e aplica apenas a parcela do componente pedida na tarefa.

**Dependências** — segue o [roteiro](../ROADMAP.md). Tarefas associadas — [M11.1](tasks/M11.1.md), [M12.1](tasks/M12.1.md).

**Ficheiros a criar ou modificar** — apps/android/, benchmarks/, tests/, docs/testing/.

**Restrições técnicas** — Segue o [guia de compilação remota](../COMPILACAO.md). Compila apenas em runners alojados pelo GitHub Actions. Para testes locais usa pacotes pré-compilados. respeita [AGENTS.md](../../AGENTS.md), o [contrato técnico](../architecture/README.md) e as decisões acima.

**Critérios de aceitação** — verifica o resultado observável definido no roteiro e regista desvios por requisito.

**Testes obrigatórios** — executa o AT da tarefa, verificações de regressão afetadas e [plano de qualidade](../testing/README.md) aplicável.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — resume ficheiros, requisitos, comandos, resultados, revisão, limitações e progresso.
