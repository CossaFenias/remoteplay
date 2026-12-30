# 01 · Núcleo e contrato da sessão

Atua como engenheiro Rust. Lê o README desta pasta e o mapa do Figma. Organiza um workspace Cargo com núcleo independente da plataforma, adaptador Windows e integração Android segundo a stack escolhida. Preserva a interface criada na etapa 00.

Modela espera → emparelhamento → negociação → transmissão → encerramento. Representa cancelamento, expiração, falha recuperável e servidor ocupado. Admite um Android por vez. Define eventos tipados e separa perfil pedido de perfil aplicado.

Escreve docs/protocol/README.md e implementa mensagens versionadas de capacidades, seleção, início, alterações, estatísticas, pedido de quadro-chave e fim. Define limites de tamanho, unidades de tempo, identificação da sessão, ordem dos bytes e erros. Usa relógio monotónico e filas limitadas. Documenta o dono de cada recurso e como cancelar tarefas.

Inclui no contrato a lista de monitores autorizados (ID opaco, nome, resolução, principal), monitor ativo, pedido de troca com identificador, confirmação, remoção e falha. Versiona a configuração do vídeo para descartar quadros antigos após a troca. Testa pedidos concorrentes e IDs obsoletos. Mantém áudio e ligação ativos durante a mudança.

Usa um estado lógico de gamepad independente dos símbolos Xbox e PlayStation. Mantém posições, tamanhos, opacidades e modo dos analógicos no Android. Distingue o layout tátil da capacidade de emulação anunciada pelo Windows.

Aceite — testa ida e volta de mensagens, versões incompatíveis, dados truncados, segundo cliente, eventos atrasados de uma sessão anterior e encerramento repetido. Liga os testes da interface ao mesmo modelo de estado.

## Negociação adaptativa e controlos

Anuncia os cinco perfis selecionáveis do guia e a capacidade de contingência automática 480p30 por codec, incluindo limites reais de descodificação. Seleciona H.264 ou HEVC automaticamente conforme suporte mútuo e latência medida. Se HEVC falhar, renegocia H.264 quando disponível. Distingue monitor e janela por tipo e ID. Sincroniza uma única origem ativa entre ambos os dispositivos.

Usa bitrate automático por defeito, com valor manual configurável. Define limiares testáveis com perdas, duração das filas e débito. Em degradação reduz primeiro bitrate, depois resolução e só por último FPS. Em recuperação sobe gradualmente com margem e período de estabilidade para evitar oscilações. Preserva a preferência original. Documenta a precedência do ajuste manual e testa com uma sequência determinística de degradação e recuperação.

Acrescenta eventos de rato relativo e absoluto, botões, deslocamento, texto e teclas físicas com modificadores. Garante libertação de teclas e botões ao interromper a sessão. Inclui pausa, retoma e atualização da saída de áudio.

## Sessão única e permissões

Reserva a sessão para um Android. Responde «Servidor ocupado» ao segundo, inclusive durante reconexão. Distingue descoberta, emparelhamento, confiança persistente e autorização de sessão. Define seis permissões independentes por dispositivo para imagem, áudio, gamepad, rato/teclado, seleção de monitor/janela e qualidade. Aplica as restrições no servidor a cada ação e informa o cliente de alterações. Ao revogar uma permissão interrompe o recurso correspondente. Ao revogar confiança termina a sessão e invalida reconexões.

Modela troca de transporte e reconexão com relógio monotónico. Neutraliza entradas antes da transição. Preserva sessão, perfil, origem, áudio, modo e layout. Revalida identidade e permissões antes de retomar, rejeita eventos do transporte anterior e evita conexões duplicadas. Cancela tentativas após 30 segundos, cancelamento manual ou paragem de emergência. Um bloqueio do PC prevalece sobre qualquer retoma automática.

## Pausas e controlo de entrada (99–100, 123–139)

Distingue pausa pelo anfitrião, bloqueio do PC, aplicação Android em segundo plano, chamada, menu aberto e bloqueio de toques. Calcula vídeo, áudio e entradas autorizadas a partir de todas as restrições ativas. Remover uma restrição não cancela as restantes. Exemplo de teste — abrir o menu, pausar pelo Windows, fechar o menu e confirmar que a pausa se mantém até à retoma pelo anfitrião. Nunca reproduzas entradas acumuladas durante a suspensão.

## Métricas e controlo de carga (146, 151–153, 166–172)

Calcula RTT p95 numa janela móvel dos últimos segundos. Documenta a janela e a quantidade mínima de amostras. Separa recolha e atualização visual configurável (250 ms a 5 s). Mede captura, conversão, codificação, filas, transporte, descodificação, apresentação e processamento de comandos quando observáveis. Usa tempos monotónicos locais. Evita subtrair relógios de dispositivos diferentes sem sincronização e somar etapas sobrepostas. Identifica o total como estimativa, documenta o método e sinaliza dados ausentes.

Seleciona automaticamente H.264 ou HEVC por testes de desempenho mútuos. Em Gamepad ativa baixa latência por defeito. Prioriza o quadro válido mais recente, respeita dependências entre quadros e recupera com quadro-chave se necessário. Se o descodificador não sustentar 720p60, aplica 720p30 com aviso e opção de repetir o teste. Distingue este limite de uma falha da rede. Usa 480p30 apenas em contingência automática. Preserva o perfil pretendido e comunica o motivo de cada redução.

Inclui pausa térmica crítica entre as restrições de sessão. A recuperação gradual só pode retomar recursos autorizados e deve respeitar a poupança de bateria e as restantes pausas.

## Contrato, dados e migrações (217–227)

Serializa mensagens de controlo num formato binário tipado, versionado e com biblioteca Rust estabelecida. Negocia protocolo independentemente da versão da aplicação. Desativa recursos opcionais incompatíveis e recusa sessões que não cumpram requisitos essenciais. Explica versões instaladas, versão necessária e procedimento de atualização offline. Testa compatibilidade entre versões e mensagens desconhecidas.

Guarda configurações Windows em TOML e histórico de sessões e diagnóstico em SQLite local. Na versão portátil mantém preferências e layouts junto ao executável, preservando credenciais no armazenamento protegido do sistema. Exporta e importa preferências e layouts sem credenciais, convites ou autorizações. Preserva o intercâmbio JSON dos layouts. Versiona esquemas, cria cópia antes da migração automática e recupera o estado anterior se falhar.

## Contrato de execução

**Objetivo** — Implementar estados e contrato partilhado.

**Contexto** — consulta o [registo de requisitos](../REQUIREMENTS.md) e aplica apenas a parcela do componente pedida na tarefa.

**Dependências** — segue o [roteiro](../ROADMAP.md). Tarefas associadas — [M0.1](tasks/M0.1.md), [M2.1](tasks/M2.1.md), [M2.3](tasks/M2.3.md), [M5.1](tasks/M5.1.md), [M9.1](tasks/M9.1.md), [M11.2](tasks/M11.2.md).

**Ficheiros a criar ou modificar** — Cargo.toml, rust-toolchain.toml, apps/, crates/, crates/{protocol,transport,core}/, docs/protocol/, crates/{pairing,core}/, crates/{transport,pairing}/, crates/{core,video}/, apps/android/, crates/core/.

**Restrições técnicas** — Segue o [guia de compilação remota](../COMPILACAO.md). Compila apenas em runners alojados pelo GitHub Actions. Para testes locais usa pacotes pré-compilados. respeita [AGENTS.md](../../AGENTS.md), o [contrato técnico](../architecture/README.md) e as decisões acima.

**Critérios de aceitação** — verifica o resultado observável definido no roteiro e regista desvios por requisito.

**Testes obrigatórios** — executa o AT da tarefa, verificações de regressão afetadas e [plano de qualidade](../testing/README.md) aplicável.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — resume ficheiros, requisitos, comandos, resultados, revisão, limitações e progresso.
