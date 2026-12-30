# 05 · Comandos virtuais para jogos

Atua como engenheiro de input em tempo real. Lê o guia e o mapa do Figma. Implementa comandos táteis no Android e um gamepad virtual no Windows para a sessão autorizada. Se o protótipo não definir o layout completo, documenta a proposta antes de a tratar como referência visual.

1. Em Compose, sobrepõe os comandos ao vídeo sem redimensionar a imagem. Segue a disposição observada. Aplica os dois layouts e as regras de interação descritas abaixo. Identifica cada dedo pelo ID, permite movimentos simultâneos, normaliza eixos e aplica zona morta ajustável. Liberta cada botão ao levantar ou cancelar o toque.
2. No núcleo Rust define um estado completo com sequência, botões, eixos e gatilhos. Atualiza docs/protocol/README.md. Prioriza input em ambos os transportes sem aguardar quadros de vídeo. Envia alterações imediatamente e repete o estado periodicamente. Ignora sequências antigas e dados de outras sessões. Garante que toques rápidos não desaparecem entre atualizações.
3. No Windows avalia um backend de gamepad compatível com XInput, mantido e com controlador assinado. Documenta suporte, licença e instalação explícita. Disponibiliza um backend de teste em memória. Se faltar o controlador, informa a limitação e mantém vídeo e áudio utilizáveis. Permite ao anfitrião desativar comandos a qualquer momento.
4. Neutraliza todos os eixos e botões ao perder foco, cancelar gestos, perder comunicação além do prazo definido, revogar autorização ou desligar. Desassocia o gamepad ao terminar.

Aceite — verifica num painel de teste de comandos e num jogo compatível. Mantém um analógico inclinado ao premir dois botões, testa toques rápidos e remove o cabo com um gatilho ativo. Confirma retorno ao neutro e ausência de comandos presos. Mede latência do toque até à reação visível no Android em Wi-Fi e USB.

## Layouts Xbox e PlayStation

Implementa ambos os layouts. Mapeia por posição física e testa cada par.

| Posição | Xbox | PlayStation |
|---|---|---|
| Inferior, direita, esquerda, superior | A, B, X, Y | ×, ○, □, △ |
| Ombros e gatilhos | LB/RB, LT/RT | L1/R1, L2/R2 |
| Clique dos analógicos | LS/RS | L3/R3 |
| Auxiliares | View/Menu | Create/Options |

Inclui direcional e dois analógicos em ambos. A troca visual mantém as ações lógicas. Usa Xbox Series X/S e DualSense PS5 como referências visuais. Ambos emulam um único comando Xbox no Windows. Inclui Home/Guide, Share/Create e L3/R3. Não implementes vibração.

## Editor tátil

Ao entrar, envia estado neutro e suspende os comandos do jogo. Permite selecionar cada botão, arrastá-lo, redimensioná-lo e alterar a transparência individualmente com prévia imediata. Ajusta a área de toque ao tamanho e mantém os controlos acessíveis dentro da área segura. Permite reposicionar os analógicos fixos.

Oferece Guardar, Cancelar e Restaurar predefinições. Persiste por layout as coordenadas normalizadas, tamanho, opacidade e modo. Recalcula os limites ao rodar ou mudar de dispositivo. Preserva posições fixas ao alternar o modo. Testa reinício da aplicação, cancelamento e recuperação de configurações inválidas.

## Regras dos analógicos

- Fixo por defeito. Cada analógico tem centro persistente e responde a gestos iniciados na sua área.
- Flutuante. Divide o ecrã Android por uma linha vertical ajustável, inicialmente em 50% da largura, incluindo as faixas exteriores ao vídeo. Um toque livre em qualquer ponto da zona esquerda cria o analógico esquerdo nesse ponto. Na zona direita, incluindo a linha divisória, cria o direito. O eixo começa neutro. Calcula a direção e intensidade pelo deslocamento desde o contacto inicial, limitado ao raio. Junto às bordas mantém a origem lógica sob o dedo mesmo se o desenho ficar parcialmente cortado.
- Ao iniciar um toque, dá prioridade aos menus e botões visíveis. Nas zonas em modo flutuante, associa o primeiro dedo livre de cada zona ao respetivo analógico até levantar ou cancelar. Cruzar a divisão ou passar sobre um botão não muda essa associação nem dispara ações. Outro dedo pode premir botões sem roubar o eixo. Ignora dedos livres adicionais na zona ocupada.
- Ao soltar um dedo, neutraliza apenas o seu controlo e oculta o analógico flutuante correspondente. Em cancelamento global, mudança de modo, layout ou orientação, neutraliza tudo antes de aceitar novos gestos.


## Configuração e perfis de jogo

- Configura cada analógico separadamente, incluindo combinações fixo/flutuante. Mantém a origem imóvel mesmo após ultrapassar o raio. Ajusta sensibilidade, zonas mortas interna e externa, inversão X/Y, curva e raio. Para L3/R3 permite duplo toque, botão dedicado ou pressão prolongada. Para cada gatilho oferece modo digital ou analógico por deslocamento.
- Tanto o direcional como o bloco ABXY e os símbolos equivalentes podem ser uma peça em cruz ou quatro botões separados. Permite configurar arrasto entre botões com transferência, sobreposição durante a transição ou retenção do botão inicial. Aplica estas regras apenas aos gestos iniciados nos botões.
- Permite criar perfis nomeados sem limite fixo, associados manualmente a jogos. Inclui duplicação, grelha, encaixe opcional, desfazer/refazer, bloqueio de posições, ocultação e restauro individual. Redimensiona por pinça, barra ou alças. Combina opacidade global e individual. Mantém o vídeo ativo ao editar.
- Exporta e importa JSON versionado. Valida limites, referências de controlo e versões. Em caso de erro preserva os perfis existentes. Testa ida e volta e nomes repetidos.

## Rato e teclado

Implementa touchpad relativo e toque absoluto na imagem, teclado Android para texto e teclado completo com Ctrl, Alt, Shift e F1–F12. Evita que um gesto gere simultaneamente ação de rato e de gamepad. Testa libertação de modificadores e botões após perda de foco. Permite alternar entre Desktop (rato e teclado) e Gamepad durante a sessão sem reiniciar o vídeo. Neutraliza o modo anterior antes de ativar o seguinte. Respeita as permissões do Windows e preserva o layout ao regressar.





## Sobreposições e gestos (132–140)

Oferece alternância Desktop/Gamepad pelo menu e por atalho configurável específico. Permite ocultar em conjunto comandos, métricas e engrenagem. Disponibiliza escolha do método de restauro e mantém uma via acessível pelo menu de sessão. Os comandos permanecem visíveis por defeito. Permite configurar o comportamento após inatividade, incluindo ocultação ou redução de opacidade.

Inclui bloqueio de toques para visualização com gesto de desbloqueio indicado antes de ativar. Distingue ocultação visual de bloqueio de entradas. Consome localmente o gesto de restauro ou desbloqueio, sem gerar cliques nem movimentos no PC. Testa conflitos com gestos do menu e analógicos flutuantes. Exclui a criação de atalhos personalizados para ações gerais.

## Interação com métricas (149, 154, 171)

Permite esconder o HUD sem alterar os comandos. Ao reposicioná-lo, evita que o arrasto ative analógicos flutuantes. No teste de latência isola as entradas do jogo e associa cada toque à resposta visual correspondente. No modo Gamepad verifica que os comandos não aguardam a fila de vídeo.

## Contrato de execução

**Objetivo** — Converter gestos em comandos autorizados.

**Contexto** — consulta o [registo de requisitos](../REQUIREMENTS.md) e aplica apenas a parcela do componente pedida na tarefa.

**Dependências** — segue o [roteiro](../ROADMAP.md). Tarefas associadas — [M6.1](tasks/M6.1.md), [M7.1](tasks/M7.1.md), [M8.1](tasks/M8.1.md).

**Ficheiros a criar ou modificar** — crates/input/, apps/, apps/android/, tests/.

**Restrições técnicas** — Segue o [guia de compilação remota](../COMPILACAO.md). Compila apenas em runners alojados pelo GitHub Actions. Para testes locais usa pacotes pré-compilados. respeita [AGENTS.md](../../AGENTS.md), o [contrato técnico](../architecture/README.md) e as decisões acima.

**Critérios de aceitação** — verifica o resultado observável definido no roteiro e regista desvios por requisito.

**Testes obrigatórios** — executa o AT da tarefa, verificações de regressão afetadas e [plano de qualidade](../testing/README.md) aplicável.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — resume ficheiros, requisitos, comandos, resultados, revisão, limitações e progresso.
