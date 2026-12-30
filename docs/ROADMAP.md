# Roteiro de desenvolvimento

Segue a ordem indicada. Cada linha abre um prompt de tarefa. Os números 00–07 identificam componentes reutilizáveis e M0–M12 indicam a ordem de execução. As dependências referem-se à entrega anterior. Se faltar equipamento, regista a validação pendente e avança no trabalho independente.

| Tarefa | Entrega | Teste de aceitação |
|---|---|---|
| [M0.0](prompts/tasks/M0.0.md) | Auditoria visual dos dois fluxos | AT-M0.0 — Confere estados, variantes, capturas, tokens e desvios documentados. |
| [M0.1](prompts/tasks/M0.1.md) | Estrutura e compilação remota | AT-M0.1 — Valida push leve e compilação manual em runners alojados pelo GitHub sem cache e confirma versões e ficheiros de bloqueio. |
| [M0.2](prompts/tasks/M0.2.md) | Ponte Android | AT-M0.2 — Instala cada APK na ABI correta, testa API 21 e repete criação e destruição da ponte. |
| [M1.1](prompts/tasks/M1.1.md) | Catálogo e servidor visual | AT-M1.1 — Compara capturas, estados e navegação com a referência, incluindo tolerância de 2 px lógicos. |
| [M1.2](prompts/tasks/M1.2.md) | Cliente visual | AT-M1.2 — Testa os três idiomas, temas, rotações e retorno em telefone e tablet com dados simulados. |
| [M2.1](prompts/tasks/M2.1.md) | Contrato e transporte local | AT-M2.1 — Verifica versões distintas, mensagens incompletas, canais autenticados e prioridade sob carga. |
| [M2.2](prompts/tasks/M2.2.md) | Ligação Wi-Fi | AT-M2.2 — Testa expiração, recusa, renovação, segundo cliente, hotspots e reconexão sem internet. |
| [M2.3](prompts/tasks/M2.3.md) | Confiança e dados locais | AT-M2.3 — Verifica seis permissões, temporização, revogação imediata, importação inválida e reversão da migração. |
| [M3.1](prompts/tasks/M3.1.md) | Primeiro vídeo real | AT-M3.1 — Confirma primeiro quadro, imagem em movimento, escolha manual de API e limpeza ao desligar. |
| [M3.2](prompts/tasks/M3.2.md) | Servidor operacional e CLI | AT-M3.2 — Compara ações da CLI e da janela. Testa X, minimizar, pausa, bloqueio e erro fatal. |
| [M4.1](prompts/tasks/M4.1.md) | Áudio sincronizado | AT-M4.1 — Mede desvio audiovisual, testa mudança de saída, chamada, volume local e restauro após falha. |
| [M5.1](prompts/tasks/M5.1.md) | USB e continuidade | AT-M5.1 — Testa PIN inválido, cabo removido, recusa, reconexão e preservação da sessão por 30 s. |
| [M6.1](prompts/tasks/M6.1.md) | Gamepad virtual | AT-M6.1 — Cruza dedos, testa divisão ajustável, gatilhos, vibração ausente, cinco toques quando suportados e neutralização. |
| [M7.1](prompts/tasks/M7.1.md) | Editor de layouts | AT-M7.1 — Testa gestos, reposição, opacidade, importação inválida e persistência após rotação. |
| [M8.1](prompts/tasks/M8.1.md) | Modo Desktop | AT-M8.1 — Confere mapeamento em barras e corte, teclas modificadoras e mudança de modo sem entradas presas. |
| [M9.1](prompts/tasks/M9.1.md) | Qualidade adaptativa | AT-M9.1 — Exercita degradação e recuperação controladas, CPU, perfis indisponíveis e mudança em até 2 s. |
| [M9.2](prompts/tasks/M9.2.md) | Monitores e janelas | AT-M9.2 — Troca em até 1 s, fecha a janela, remove monitor e verifica isolamento da imagem. |
| [M10.1](prompts/tasks/M10.1.md) | HUD compacto | AT-M10.1 — Confere p95 com amostras conhecidas, intervalos extremos e aviso com HUD oculto. |
| [M10.2](prompts/tasks/M10.2.md) | Diagnóstico e calibração | AT-M10.2 — Compara estimativa com vídeo externo, verifica exportação sem dados sensíveis e expiração aos 30 dias. |
| [M11.1](prompts/tasks/M11.1.md) | Recursos no Galaxy A03 Core | AT-M11.1 — Compara modo normal e leve no aparelho. Documenta picos, memória estabilizada e limites medidos. |
| [M11.2](prompts/tasks/M11.2.md) | Energia e ciclo de vida | AT-M11.2 — Simula estado crítico, chamada e bloqueio sobrepostos. Testa recuperação, remoção e encerramento por memória. |
| [M12.1](prompts/tasks/M12.1.md) | Qualificação da versão | AT-M12.1 — Aplica todos os critérios do plano, incluindo ciclos, cobertura, ensaios de 1 h e pré-Stable de 4 h. |
| [M12.2](prompts/tasks/M12.2.md) | Pacotes e release automática | AT-M12.2 — Valida publicação por tag, downloads separados, instalação offline, coexistência, atualização, desinstalação e ABI. Atualiza o relatório final. |
