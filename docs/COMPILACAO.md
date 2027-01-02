# Compilação remota e releases

Decisões Q301–306 para [CossaFenias/remoteplay](https://github.com/CossaFenias/remoteplay). Endereço Git fornecido pelo proprietário — `https://github.com/CossaFenias/remoteplay.git`.

O repositório é público por decisão do proprietário. Trata os ficheiros, registos e artefactos do Actions como públicos. Usa o endereço noreply do GitHub nos commits deste projeto. Exclui credenciais, dados pessoais e chaves de assinatura. O envio de tags de versão implica publicação pública quando M12.2 estiver implementada.

## Verificar M10.2 · Diagnóstico e calibração

Usa o servidor e apenas o APK Wi-Fi da ABI correcta indicados no [relatório](testing/0.1.0-dev.md). Não precisas de compilar no PC. Utiliza só o padrão animado ou uma janela com conteúdo sintético.

1. Abre **Diagnóstico** no Windows. Confere os recursos e as capacidades. DX indica a existência de um monitor, AVC e HEVC indicam codificadores registados, PCM indica uma saída de áudio e ViGEm indica o ficheiro configurado. A presença não garante funcionamento. Um traço indica ausência ou falta de medição. GPU e ENC mostram o pico entre instâncias do sistema. Na linha da ligação lê, por ordem, o débito do vídeo, o tempo de trabalho local e o envio (TX). O estado ADB é 0 quando inactivo ou sem executável, 1 com a ferramenta disponível, 2 quando falta autorização, 3 com túnel activo e 4 em caso de falha. A revisão junto de Exportar é o contador de operações locais.
2. Autoriza a imagem no Android. Aguarda a recomendação e confirma que o perfil escolhido não foi alterado. Inicia a transmissão. Na engrenagem abre **Diagnóstico** e escolhe **Teste completo**. Confere os FPS, o RTT e o débito. A percentagem de falhas é das sondagens. Repete em USB e Wi-Fi, com e sem carga.
3. Mantém o servidor visível. Toca na terceira linha da direita no Android. Confirma o círculo e a moldura verdes no PC e verifica que o jogo não recebe o toque. Distingue o RTT da resposta e o atraso visual do marcador.
4. Exporta TXT e JSON nos dois lados. O Windows substitui o ficheiro do mesmo formato na pasta das preferências. No Android escolhe um destino local. Confere a ausência de nomes, caminhos, endereços, PIN, chaves e conteúdo. As cópias exportadas ficam sob o teu controlo. Só o histórico interno expira aos 30 dias.
5. Desliga uma função de cada vez. Confere o aviso, as funções restantes, a retoma e as condições de autorização. Verifica o comportamento com ADB indisponível, saída de áudio removida e controlador ausente. Não instales componentes nem alteres a firewall para este ensaio.

### Comparação com câmara externa

Filma simultaneamente os dois ecrãs com um contador visual crescente, após o aquecimento. Usa a frequência real da gravação, idealmente 240 imagens/s ou mais. Para cada transição anota os índices dos primeiros fotogramas em que o mesmo valor aparece no PC e no Android. Regista a estimativa do diagnóstico para o mesmo perfil e intervalo estável. Anota separadamente as transições ausentes. Não mistures rotas, perfis ou testes de toque.

Guarda apenas números num CSV local em `dist/latency.csv` com o cabeçalho `pc_frame,phone_frame,estimate_ms`. Com uma gravação de 240 imagens/s, usa `python -B scripts/compare_latency.py dist/latency.csv --fps 240`. Regista amostras, mediana, p95, erro absoluto médio e resolução temporal. A 240 imagens/s cada passo representa cerca de 4,17 ms. Considera ainda a exposição e o varrimento. Não publiques a gravação no repositório.

## Verificar M10.1 · HUD compacto

Usa o servidor interno e o APK Wi-Fi M10.1 da ABI correcta, identificados no [relatório](testing/0.1.0-dev.md). Repete em Wi-Fi local e USB com o padrão animado e depois com uma janela sintética. Não uses dados pessoais.

1. Confirma o HUD visível no canto superior esquerdo. Aguarda cinco respostas antes de conferir o ping p95. Compara a captura de uma imagem imóvel e de uma animação com os quadros recebidos. Uma textura repetida pode manter a recepção activa.
2. Abre a engrenagem e **Visibilidade do HUD**. Experimenta 250 ms e 5000 ms, altera a letra, as cores e as duas opacidades. Em **Arrastar HUD**, arrasta até aos limites e toca em **Concluído**. Confirma que o jogo não recebe esse gesto. Volta ao vídeo e reinicia a aplicação para verificar a persistência.
3. Oculta os comandos e confirma que o HUD permanece. Oculta apenas o HUD e verifica os comandos. Numa rede de ensaio degradada confirma o aviso discreto e o seu desaparecimento após recuperação. Repõe os valores iniciais.
4. Repete nos três idiomas e dois temas, em telemóvel e tablet. Verifica a rotação, a mudança de origem e a retoma. Regista a cadência observada, os contadores independentes e as condições do ensaio segundo o [plano](testing/README.md).

## Verificar M9.2 · Monitores e janelas

Usa o servidor interno e apenas o APK Wi-Fi da ABI indicada no [relatório](testing/0.1.0-dev.md). Os dois pacotes têm de incluir a M9.2. Começa com o padrão animado e usa apenas conteúdo sintético. O áudio continua a incluir todas as aplicações do PC mesmo quando partilhas uma única janela.

1. Em **Controlos → Origem**, usa **Alterar** para percorrer o padrão, monitores e janelas. Confere o nome local, o número e a resolução. Confirma em **Concluído**. A opção de retorno aos controlos permite sair sem aplicar a origem. A bandeja também abre o selector.
2. Guarda o Android e autoriza **Origem** em **Dispositivos e dados**. Activa **Disponibilizar no Android** para cada alternativa. No Android abre **Definições da sessão → Origem**. Verifica o estado pendente e a primeira imagem. Troca localmente durante um pedido remoto, retira a autorização e tenta de novo. Confirma que um convidado não muda a origem.
3. Usa um monitor secundário à esquerda, outro DPI e orientação vertical. Verifica barras, esticamento e corte central, toques nos cantos e nas barras, ancoragem do comando e ausência de zoom. O modo Desktop está em **Entrada e sobreposições** e exige um monitor com permissão de rato e teclado.
4. Sobrepõe uma janela de outra cor à seleccionada, minimiza-a e fecha-a. Confirma que o vídeo nunca revela o fundo ou outra janela. Volta a escolher um monitor, remove-o e verifica a limpeza da imagem sem troca automática. Confirma que a sessão e o áudio continuam e os comandos voltam ao estado neutro.
5. Testa o cursor em Auto, ligado e oculto. Confere antes e depois a resolução e a frequência físicas. Testa Windows 10 e 11, SDR, WGC e DXGI. Consulta os [limites de compatibilidade](decisions/M9.2.md).
6. Filma o toque de selecção e o primeiro quadro confirmado da nova origem em ambos os sentidos, por Wi-Fi e USB. Divide a contagem de quadros pela frequência da câmara e regista cada tentativa. O objectivo é até 1 s. Não registes QR, credenciais ou títulos pessoais.

## Verificar M9.1 · Qualidade adaptativa

Usa o ZIP interno Windows e apenas o APK Wi-Fi da ABI do dispositivo indicados no [relatório](testing/0.1.0-dev.md). O APK também suporta USB. Mantém o padrão de teste animado para evitar capturas pessoais.

1. Emparelha como convidado. Abre a engrenagem e **Qualidade**. Confirma que é só de leitura. Guarda o dispositivo e autoriza a qualidade no Windows. Podes usar `remoteplay.exe devices` e `remoteplay.exe device N toggle quality` após confirmar o índice e o estado.
2. Começa em 720p60. Em Performance e Balanced escolhe 30 ou 60 FPS. Em Quality escolhe 1440p60. Verifica os perfis indisponíveis, o perfil ativo e o codec em `remoteplay.exe diagnostics`. O modo 480p30 é automático. Alterna entre automático e manual com o botão central da taxa e ajusta com − e +.
3. Com vídeo em movimento, limita a rede de teste progressivamente. Regista taxa, resolução, FPS e motivo. Retira o limite, verifica a recuperação por patamares de cinco janelas estáveis e confirma a preferência original. Repete com USB, carga do PC e um descodificador lento. Usa **Repetir teste** para voltar a avaliar o dispositivo.
4. Em três PCs com Intel, NVIDIA e AMD, compara a identificação com o codificador ativo. Testa falha de HEVC, retorno a H.264 e o modo automático sem aceleração disponível. Verifica o aviso persistente de CPU, o modo CPU forçado e a revogação de qualidade durante a sessão.
5. Filma a ação de seleção e o primeiro quadro novo no Android. Conta os quadros decorridos e divide pela frequência da câmara. Exige até 2 s por mudança e regista todas as tentativas por perfil e por transporte, incluindo falhas. Confirma continuidade do áudio, comandos e sessão. Segue a [matriz física](testing/README.md) e evita gravar QR, PIN e outras aplicações.

## Verificar M8.1 · Modo Desktop

Usa os dois pacotes internos do [relatório AT-M8.1](testing/0.1.0-dev.md), o ZIP Windows e apenas o APK da ABI do teu Android. O modo Desktop não requer o controlador Xbox. Usa um documento de teste sem conteúdo pessoal.

1. Emparelha por Wi-Fi e guarda o Android ao aprovar no Windows. Começa pelo padrão de teste. No Android abre a engrenagem e muda o modo de controlo para Desktop. Confirma que o PC não recebe entradas. Em **Dispositivos e dados** escolhe apenas esse Android e activa **Rato e teclas**. A permissão de imagem também é necessária. Escolhe **Controlos → Origem** e selecciona o monitor principal e regressa ao vídeo.
2. O primeiro modo é Gamepad. Toca no indicador Wi-Fi ou USB para alternar. Em **Entrada e sobreposições** podes desactivar esse atalho e escolher entre touchpad e toque absoluto. Testa também o último modo depois de reabrir o cliente. A autorização continua a ser decidida pelo PC.
3. No touchpad, arrasta para mover e toca brevemente para clicar. Mantém o botão esquerdo premido com outro dedo para arrastar. Testa o botão direito e as setas de deslocamento. No toque absoluto verifica centro, cantos e margens em manter proporção, esticar e corte central. Os toques em barras não devem produzir cliques.
4. Abre **Teclado** e testa Ctrl, Alt, Shift, F1–F12 e as setas numa aplicação sem privilégios elevados. Um modificador tocado aplica-se à próxima tecla. Testa também manter premido. Em **Texto** introduz até 24 unidades UTF-16 por envio e escolhe **Enviar**. Verifica acentos e emoji numa aplicação compatível. Nunca introduzas segredos no teste.
5. Com um botão ou modificador premido, troca de modo, abre o menu, roda 180°, retira o foco, bloqueia entradas no Windows, revoga a permissão e retira o cabo. Repete separadamente por Wi-Fi e USB com a mesma identidade autorizada. Confirma libertação e ausência de comandos antigos. Verifica continuidade audiovisual no menu e preservação do layout ao regressar.
6. Ocultar mantém as áreas de entrada activas. Toca uma ou duas vezes no canto superior esquerdo, conforme a opção de restauro. O bloqueio de toques suspende a entrada. Mantém o dedo premido para desbloquear. **Voltar** permite recuperar o menu. Testa a redução de opacidade e a ocultação após dez segundos sem contacto. Repete com analógicos flutuantes e confirma que os gestos de recuperação não movem o cursor nem accionam botões.
7. No fim desactiva **Rato e teclas** se já não precisares de acesso. A operação depende da janela em foco no PC. O Windows pode impedir entradas em janelas elevadas e no ambiente de trabalho seguro.

## Verificar M7.1 · Editor de comandos

Usa o servidor interno M6.1 e o APK Android M7.1 adequado à ABI. Consulta o [relatório AT-M7.1](testing/0.1.0-dev.md). A edição é local e não exige instalar um controlador. Para verificar o efeito no jogo é necessário o ambiente de teste da M6.1.

1. Abre uma transmissão autorizada. Mantém um botão premido enquanto abres a engrenagem. Entra em **Editor de comandos**. Confirma a libertação no PC, a continuidade do vídeo na prévia e a ausência de entradas no jogo durante toda a edição.
2. Toca num comando para seleccionar. Arrasta para mover e usa a pinça, os cantos ou a barra de tamanho. Ao tocar no comando, a barra de opacidade passa a ajustar a selecção. Toca na legenda da opacidade para alternar entre o conjunto e a selecção. Com 50% em cada ajuste a opacidade combinada é 25%. Usa a etiqueta da prévia para mudar o estilo.
3. Selecciona o analógico esquerdo ou direito para mudar o seu modo. Confirma a posição ao regressar ao modo fixo. Em **Ferramentas**, testa a grelha, o encaixe, o bloqueio e a ocultação. Para restaurar, escolhe o comando oculto na lista e desactiva a ocultação. Experimenta desfazer, refazer, repor e cancelar.
4. Em **Perfis**, define o nome do layout e, opcionalmente, o jogo. Guarda para aplicar. Duplica com outro nome. Escolhe manualmente um perfil na lista e guarda para o activar. Ao escolher outro perfil, o rascunho actual é substituído. Confirma que um nome repetido não substitui outro perfil.
5. Usa **Importar** ou **Exportar** para abrir o painel de ficheiros. Escolhe um documento local JSON. O ficheiro contém nomes e definições do layout. Evita nomes pessoais se o fores partilhar. A importação entra na prévia. Guarda com nome disponível para aplicar. Testa cancelar, ficheiro truncado, versão desconhecida e ficheiro superior a 64 KiB. Confirma que os perfis guardados ficam intactos.
6. Roda o dispositivo, reinicia o cliente, testa ambas as orientações horizontais e repete em tablet. Confirma áreas de toque, opacidade, perfil activo e posições junto aos limites. Repete com os dois estilos, os três idiomas e os dois temas. Verifica a retoma depois de fechar o selector do sistema, que pode suspender a imagem por privacidade.

## Verificar M6.1 · Gamepad

Usa os artefactos indicados no [relatório AT-M6.1](testing/0.1.0-dev.md). Mantém apenas o ZIP Windows e o APK da ABI do teu Android. Os APKs internos com nome Wi-Fi aceitam os dois transportes.

1. Testa primeiro sem controlador. Autoriza imagem e gamepad no servidor, inicia a transmissão e confirma que o painel de sessão indica a indisponibilidade Xbox. Confirma que o vídeo e o áudio continuam. O aviso aparece após a tentativa de ligação do comando.
2. A saída Xbox é experimental. O [fabricante encerrou a manutenção do ViGEm](https://docs.nefarius.at/projects/ViGEm/End-of-Life/). Não há instalação automática. Para o ensaio de compatibilidade usa apenas um PC de teste com o ViGEmBus assinado já instalado e o ViGEmClient x64 de origem verificada. A instalação do controlador pelo responsável do PC requer autorização administrativa explícita. Não desactives a verificação de assinaturas. Define a variável de ambiente `REMOTEPLAY_VIGEM_CLIENT` apenas no processo de teste com o caminho absoluto da DLL local de confiança antes de abrir o servidor. Sem essa variável a aplicação não carrega a DLL.
3. No Android abre a engrenagem e **Estilo do comando**. Alterna entre DualSense e Xbox. Confere em `joy.cpl` e num jogo XInput se existe apenas um dispositivo. Verifica todos os pares de botões, incluindo os cliques. Share e Create usam a acção View. Testa Guide num ambiente em que o sistema permita observar essa entrada. Não há vibração.
4. Testa os dois analógicos fixos e depois apenas um flutuante. Muda a divisão de 50% para 60%. Inicia toques nas margens, sobre a linha e junto dos limites. Cruza os dedos. Mantém os dois analógicos inclinados enquanto carregas em dois botões e num gatilho, se o painel aceitar cinco contactos. Levanta um dedo de cada vez. Testa toque rápido, duplo toque, pressão prolongada, arrasto com transferência, sobreposição e retenção. Compara gatilho digital e arrasto analógico para baixo.
5. Muda raio, inversão, resposta, sensibilidade e zonas mortas de cada lado. Confirma o restauro após fechar e abrir o cliente. Testa menu, perda de foco, rotação, bloqueio do PC, pausa, `remoteplay.exe input lock`, `remoteplay.exe input unlock`, revogação e remoção do cabo com o gatilho premido. Confirma que o comando fica neutro e é removido ao sair. Verifica que não regressam entradas antigas ao retomar.
6. Repete por Wi-Fi e USB. Filma o toque e a reacção no Android com uma câmara de alta velocidade. Regista frequência, amostra, mediana, p95 e incerteza por transporte. O prazo de silêncio de 200 ms é um mecanismo de segurança e não mede a latência.

## Verificar M5.1 por USB

Usa o ZIP `windows-visual-demo` e apenas o APK `android-wifi-armeabi-v7a` ou `android-wifi-arm64-v8a` adequado à ABI, indicados no [relatório AT-M5.1](testing/0.1.0-dev.md). Os pacotes internos mantêm os nomes anteriores e incluem os dois transportes. Não é necessário compilar no PC.

1. Abre `remoteplay.exe` e escolhe **USB / ADB**. Se o Windows não encontrar o ADB, selecciona o `adb.exe` de uma pasta local de Platform Tools de confiança. Mantém os ficheiros dessa distribuição juntos. A selecção manual vale para esta execução.
2. Activa a depuração USB no Android, liga um cabo de dados e confirma a identidade do PC no aviso do sistema. Recusa primeiro para testar a ausência de acesso. Depois autoriza apenas o PC de teste. Se houver vários Android identificados, escolhe o pretendido no painel. Se o ADB não os distinguir, mantém só esse aparelho ligado.
3. Sem Wi-Fi, confirma a apresentação do PIN no PC. No Android abre **PIN por USB**. Testa menos de seis dígitos, limpar, cancelar, uma tentativa errada, cinco falhas e expiração aos 120 segundos. Usa o botão de expiração para renovar. Não publiques PINs, códigos QR, números de série nem conteúdo transmitido.
4. Introduz o PIN actual. Não há nova confirmação da aplicação Windows. Confirma o aviso sobre o áudio de todo o PC. Inicia a transmissão e verifica vídeo, som e indicador USB nos dois lados. Confirma a origem e o campo `usb` com `.\remoteplay.exe status | Out-Host`.
5. Numa sessão Wi-Fi autorizada, liga o cabo enquanto vês o vídeo. Recusa a mudança e confirma que o Wi-Fi continua activo. Retira o cabo, aguarda a detecção da ausência e volta a ligá-lo. Aceita a mudança. Verifica que a geração, a origem, o perfil, o volume e as preferências se mantêm.
6. Nas definições da sessão, testa **Voltar ao Wi-Fi** activa e desactivada. Retira o cabo. Por defeito, uma sessão com rota Wi-Fi autorizada tenta recuperá-la. Se o PC pedir confirmação, testa aceitar e recusar. Sem autorização anterior, volta a emparelhar por QR. Para uma credencial protegida, desbloqueia primeiro a ligação Wi-Fi.
7. Repete a interrupção e volta a ligar antes de 30 segundos. Depois repete deixando expirar o prazo. Confirma que tentativas sucessivas não reiniciam o contador. Testa também Cancelar, bloqueio do PC, pausa e revogação. Verifica que o servidor elimina a sua própria associação ao sair normalmente e preserva outras associações ADB. A remoção abrupta pode exigir verificação manual com `adb reverse --list`.
8. Depois do ensaio desactiva a depuração USB se já não a utilizares. Em caso de conflito com a porta 47985, confirma primeiro quem usa essa associação. A aplicação não substitui túneis existentes.

## Verificar M4.1 por Wi-Fi

Escolhe os pacotes internos do [relatório da M4.1](testing/0.1.0-dev.md). Descarrega apenas o ZIP Windows e o APK da ABI necessária. O ZIP inclui a licença do Opus. A aplicação não precisa de instalar codecs no PC.

1. Antes de autorizar, fecha aplicações com som privado. A permissão abrange **todo o som da saída predefinida do PC**, incluindo notificações, mesmo com o padrão de vídeo. Confirma o volume e o estado de silêncio iniciais. Segue o emparelhamento abaixo e inicia a transmissão.
2. No PC abre **Controlos**. Testa a saída Android e depois Android + PC. Na CLI usa `audio android` e `audio both`. Com `audio mute` suspende a transmissão do som e com `audio unmute` retira a restrição temporária. Confirma a permissão do dispositivo. Em `status`, o campo `audio` indica 0 em repouso, 1 com captura aberta ou 2 durante falha de abertura. A captura aberta por si só não comprova que o som chegou.
3. No Android abre a engrenagem. Toca em Volume para mudar o ganho local em passos de 10%. Confirma que o volume do PC fica igual. Testa altifalante e auscultadores. Com o áudio em segundo plano desactivado, usa Home e bloqueia o ecrã. Repete com a opção activa e confirma a reprodução e a notificação onde o sistema a permita.
4. Faz uma chamada durante a sessão. Verifica a interrupção de som e imagem e a remoção das permissões remotas. Pausa também no PC antes de desligar a chamada. A reprodução só deve voltar após retoma autorizada. Repete com revogação de áudio e bloqueio do PC.
5. Troca a saída predefinida do Windows durante a transmissão. Verifica se o som acompanha a mudança, se a saída anterior recupera o estado inicial e se o vídeo continua. Testa a saída inicialmente silenciada e alterações manuais. Num ambiente isolado, termina apenas o processo principal e confirma o restauro pelo auxiliar. Se o controlador também silenciar a captura, testa Android + PC e regista o dispositivo. Se necessário, repõe manualmente o silêncio no Windows.
6. Para medir sincronização, usa uma fonte de teste autorizada com flash e impulso simultâneos. Regista os dois sinais no Android com um único gravador externo, mede a separação temporal por evento e indica resolução, número de amostras, mediana e p95. Compara em rede estável e com variação de atraso. A indicação A/V nas definições estima a diferença antes da correcção de vídeo. Um valor positivo significa que a imagem está adiantada. Não inclui toda a latência física.

## Verificar M3.2 no Windows

Escolhe os artefactos internos do [relatório AT-M3.2](testing/0.1.0-dev.md). O servidor com interface continua no ZIP `windows-visual-demo`. A sonda `windows-x64-probe` só verifica a identidade da aplicação. O cliente é `android-wifi-armeabi-v7a` ou `android-wifi-arm64-v8a` consoante a ABI. Mantém a firewall ativa. Não publiques imagens de QR, credenciais, endereços ou conteúdo do monitor.

1. Extrai o ZIP e abre `remoteplay.exe`. Sem argumentos, inicia o servidor real numa interface IPv4 privada. Confere o endereço antes de partilhar. Para escolher uma interface, usa `.\remoteplay.exe --wifi 192.168.1.10` com o endereço privado do PC. Acrescenta `--portable` para guardar preferências junto do executável. A demonstração simulada requer `--demo`.
2. Abre as preferências pelo símbolo do monitor ou F1. Confirma o arranque automático e Sempre visível desativados. Move a janela, redimensiona, minimiza e verifica a barra de tarefas. No primeiro × confirma a pergunta, testa Cancelar e escolhe a bandeja ou a saída. Reabre e altera a escolha nas preferências. Retira um monitor e verifica a recuperação da posição.
3. Testa o menu da bandeja em espera, ligado, pausado e parado. Compara os estados e as ações da janela com a CLI abaixo. Parar encerra a sessão e liberta as portas. Sair termina o processo. O arranque com o Windows é opcional e regista o caminho atual na conta do utilizador. Para o testar, ativa a opção, termina a sessão do Windows, volta a entrar, confirma a bandeja e desativa a opção antes de mover a pasta.
4. Emparelha por QR, inicia o padrão e segue o ensaio M3.1. A partilha do monitor está em **Controlos → Origem**. Testa o comportamento ao ligar, inclusive a minimização após cinco segundos. Em **Pausar**, confirma que o vídeo desaparece e o Android mostra a mensagem traduzida. Bloqueia o PC, tenta retomar e confirma que nenhum recurso volta a funcionar antes do desbloqueio. Experimenta também a revogação.
5. Compara `powercfg /requests` antes, durante e depois do vídeo, com a opção de manter o monitor ligado ativa e inativa. Testa sobrecarga local e rede lenta separadamente. Verifica o aviso, o perfil pedido e a recuperação com nova ligação. Não interpretes os valores configurados como medições.
6. Testa o encerramento normal, a saída com sessão e o reinício após uma terminação abrupta num ambiente isolado. Confirma a ausência de processo residual, o fim dos pedidos de energia e a necessidade de nova autorização quando aplicável. A falha de interface dos testes automatizados é simulada.

Se arrancar sem uma rede privada, o servidor fica à espera e tenta novamente a cada três segundos. Escolhe **Parar** antes de ligar o cabo ou o Wi-Fi e confirma que continua parado. Escolhe **Iniciar** para voltar a procurar a rede. A CLI mostra `online=false` tanto em espera por rede como quando está parado. A janela distingue os dois estados.

### CLI local da M3.2

Abre o terminal na pasta do servidor. Em PowerShell, usa o canal de saída para aguardar a conclusão de cada chamada do executável gráfico.

```powershell
.\remoteplay.exe --help | Out-Host
.\remoteplay.exe status | Out-Host
.\remoteplay.exe diagnostics | Out-Host
.\remoteplay.exe devices | Out-Host
```

| Comandos após o executável | Efeito |
|---|---|
| `show`, `server start`, `server stop`, `exit` | Abrir janela, iniciar ou parar a escuta, terminar o processo. A CLI atua na instância já aberta. |
| `approve G`, `deny G` | Usa o número de geração de `status` apenas depois de confirmar a origem do pedido. A aprovação no terminal só vale para a sessão atual. |
| `pause`, `resume`, `disconnect` | Pausar, retomar ou terminar a sessão. |
| `sources`, `source ID`, `offer ID`, `cursor auto`, `cursor on`, `cursor off` | Listar origens, seleccionar o ID, alternar a oferta ao Android e configurar o cursor. Os IDs são temporários. |
| `source pattern`, `source primary`, `profile auto`, `profile 720p30`, `profile 720p60`, `profile 1080p30`, `profile 1080p60`, `profile 1440p60`, `bitrate auto`, `bitrate N` | Escolher origem ou definir perfil e taxa no PC. N aceita 1–30 Mb/s. Cada opção local tem prioridade até `auto`, reposição ou nova sessão. |
| `audio mute`, `audio unmute`, `input lock`, `input unlock` | Restringir recursos temporariamente. O bloqueio de entrada interrompe a saída do comando da M6.1. |
| `audio android`, `audio both` | Desde a M4.1, pedir reprodução apenas no Android ou também no PC durante a sessão actual. |
| `device N toggle R`, `device N revoke` | Usa o índice atual a partir de 1. Os valores de R são `image`, `audio`, `gamepad`, `desktop`, `source`, `quality` e `auto`. Confirma o resultado com `devices` antes de repetir. |

O código 0 indica aceitação. A mensagem `Queued` significa que o pedido ainda aguarda processamento. O código 1 indica falha no arranque, 2 sintaxe inválida, 3 instância indisponível, 4 estado incompatível e 5 falha da operação. Verifica a máscara em `devices` pelos seis primeiros recursos da tabela, do bit 0 ao 5. O RTT inclui processamento do cliente. A transmissão real exige confirmação no equipamento.

## Verificar M3.1 por Wi-Fi

1. Usa apenas o build conjunto indicado no [relatório AT-M3.1](testing/0.1.0-dev.md). Escolhe `windows-visual-demo` e `android-wifi-armeabi-v7a` ou `android-wifi-arm64-v8a`. Verifica o SHA e a assinatura. Preserva os dados existentes em caso de conflito de assinatura.
2. Numa rede privada, segue o arranque `--wifi` e o emparelhamento QR da M2.2. A transmissão usa portas UDP dinâmicas além das portas de admissão e descoberta. Confirma o pedido e a permissão de imagem. Mantém o monitor privado até escolheres partilhá-lo.
3. Toca em **Iniciar transmissão**. Confirma o primeiro quadro, a barra em movimento e o contador crescente. Verifica a orientação, as barras laterais e a opção de continuar após Voltar. Não uses o valor do perfil como medição.
4. Prepara um ambiente de trabalho sem dados pessoais. Clica em **Controlos → Origem** e selecciona o monitor principal. Move uma janela de teste e confirma que apenas o monitor autorizado aparece no Android. Volta ao padrão antes de sair do ambiente de teste.
5. Em **Vídeo avançado**, testa Auto, WGC e DXGI com o monitor ativo. Testa o codificador Auto, GPU e CPU. Verifica o aviso de software e a indicação de incompatibilidade. Altera uma opção de cada vez e repõe as predefinições. Confirma a imagem após cada mudança.
6. Testa perda de rede, bloqueios, revogação, destruição da superfície e remoção da origem. Verifica que o cliente limpa a imagem e que nenhum outro monitor é transmitido. Termina a sessão em ambas as pontas em ensaios separados. Repete o arranque e confirma a libertação dos recursos. Regista sistema, ABI, controlador, tempos e resultado no relatório sem imagens pessoais, QR ou chaves.

## Verificar M2.3 por Wi-Fi

1. Usa o [build conjunto](https://github.com/CossaFenias/remoteplay/actions/runs/53027043210) e confere o resultado dos dois jobs. Escolhe apenas `windows-visual-demo` e `android-wifi-*` da ABI correta. O protocolo de resposta mudou. Atualiza os dois lados e repete a leitura do QR. Mantém os dados existentes se uma assinatura diferente impedir a atualização.
2. Inicia o servidor com `--wifi` e o IPv4 privado, como no guia M2.2. Acrescenta `--portable` para manter as preferências e os layouts em `RemotePlay-RS-dev` junto ao executável. O diretório normal é `%LOCALAPPDATA%\RemotePlay-RS-dev`. O histórico permanece aí nos dois modos. As credenciais ficam no Gestor de Credenciais do utilizador Windows.
3. No primeiro pedido, testa **Recusar**. Com outro QR, aceita sem confiança e termina a sessão. O acesso seguinte deve exigir novo QR. Para guardar o dispositivo, ativa **Confiar neste dispositivo** antes de permitir. No Android, **Ligar ao PC autorizado** usa o último PC guardado. A opção **Desbloqueio local** em **Privacidade e dados** usa a credencial do dispositivo. **Esquecer PC** elimina o acesso local. Para retirar a autorização no Windows, usa **Revogar**.
4. Em **Dispositivos e dados**, percorre os dispositivos no seletor Android. A idade da última ligação aparece em minutos. Altera individualmente imagem, áudio, gamepad, rato e teclas, origem e qualidade. O cliente apresenta a máscara efetiva no próximo contacto. A retoma automática está desativada por defeito. A opção de Não Incomodar indica indisponibilidade nesta versão.
5. O atalho global inicial é `Ctrl+Alt+F9`. Usa o botão do atalho para percorrer F1 a F11. Em caso de conflito, a configuração anterior é preservada. O atalho termina a sessão e impede que os pedidos antigos a retomem. O novo acesso continua sujeito à política de confiança.
6. **Exportar** escreve `preferences.json` no diretório de preferências. Confirma antes de substituir o ficheiro. Para importar, coloca aí uma cópia válida e seleciona **Importar**. Autorizações, histórico e material secreto ficam excluídos. **Repor** restaura as preferências e os layouts predefinidos. Os botões de histórico e eventos apagam apenas a categoria escolhida, após confirmação. As cópias de migração são independentes.

## Verificar M2.2 por Wi-Fi

1. Usa os artefactos internos do [Windows](https://github.com/CossaFenias/remoteplay/actions/runs/53022578516) e do [Android](https://github.com/CossaFenias/remoteplay/actions/runs/53022857883). O build manual normal produz `windows-visual-demo` e os dois `android-wifi-*`. Para atualizar só os APKs seleciona `android_only`. Não precisas de instalar Rust, Android Studio ou Gradle.
2. Extrai o ZIP Windows. Na pasta do executável, abre o PowerShell e executa `.\remoteplay.exe --wifi 192.168.1.10`, substituindo o exemplo pelo IPv4 privado da interface ligada à rede de teste. Usa a interface do hotspot quando o PC fornece a rede. Nos pacotes anteriores à M3.2, sem argumentos abre a demonstração simulada. Não partilhes o QR nem o fotografes para o relatório.
3. Usa `android-wifi-armeabi-v7a` para o Galaxy A03 Core ARMv7 ou `android-wifi-arm64-v8a` para ARM64. Instala o APK verificado correspondente. O pacote `com.cossa.remoteplay.wifi` preserva as demonstrações anteriores. Uma assinatura diferente exige autorização antes de qualquer remoção.
4. Abre RemotePlay Wi-Fi. Confere o cartão, desativa a pesquisa automática, volta a abrir e usa a procura manual. A descoberta depende da passagem de difusão UDP na rede local. Se não surgir o cartão, usa o leitor QR. Não há introdução manual de IP no Android.
5. Abre o leitor e autoriza a câmara. No Windows, escolhe **Ampliar QR** e aponta a câmara para o código. Confirma a origem do pedido no Windows antes de autorizar. Experimenta também recusar e ler um QR novo. O contador renova o código automaticamente aos 120 segundos. O ensaio termina na confirmação da ligação, sem vídeo.
6. Testa um segundo Android durante a sessão, uma quebra inferior a 30 segundos e outra superior a 30 segundos. Repete em rede sem internet, hotspot Windows e hotspot Android. Regista apenas os resultados e as versões. Mantém a firewall ativa. Para terminar, usa Desligar ou fecha o servidor.

## Verificar M2.1 no Actions

No [build manual](https://github.com/CossaFenias/remoteplay/actions/workflows/build.yml), seleciona apenas `core_only` além do valor inicial de `cold`. O runner Ubuntu executa o Clippy, os testes do núcleo, protocolo e transporte, a cobertura e a formatação. Os resultados ficam no registo do job `core`. Não é necessário descarregar ficheiros. Para rever novas dependências Rust, combina `core_only` e `windows_lock`. O Actions gera a proposta `rust-lock`. Confere o SHA do commit, o resumo do artefacto, as licenças e a diferença antes de integrar o ficheiro. Volta a executar sem `windows_lock` para validar o grafo fixado.

## Verificar M1.2 no Android

1. Abre o [build manual](https://github.com/CossaFenias/remoteplay/actions/workflows/build.yml). Mantém `cold` ativo para a execução completa. Para repetir só o Android, marca `android_only` e deixa desmarcados `core_only`, `windows_only`, `windows_lock` e `refresh_locks`. O modo `refresh_locks` gera apenas o artefacto temporário `android-lock` para revisão.
2. Espera pelo resultado do Actions. Confirma o commit, a assinatura de desenvolvimento, as ABIs, o manifesto com mínimo 21 e o teste de comparação. Para rever os ecrãs sem instalar nada, extrai `android-visual-review` e abre `index.html`. O CSV conserva as diferenças face ao Figma, incluindo o HUD compacto.
3. Confirma a ABI exposta pelo Android com `adb shell getprop ro.product.cpu.abilist`. Escolhe **apenas um** ZIP, `android-visual-armeabi-v7a` ou `android-visual-arm64-v8a`. Confere o tamanho e o SHA-256 com o Actions antes de extrair. O Galaxy A03 Core observado usa ARMv7. Os pacotes sem `visual` continuam a servir para os testes da ponte M0.2.
4. A variante interna usa `com.cossa.remoteplay.visual`. Verifica se já existe com `adb shell pm list packages com.cossa.remoteplay.visual`. Para uma primeira instalação em ARMv7 usa `adb install -t remoteplay-armeabi-v7a-demo.apk`. Em ARM64 troca o nome do ficheiro. Se uma instalação anterior tiver outra assinatura de desenvolvimento, preserva os dados e pede autorização antes de a remover.
5. Abre **RemotePlay-RS Client**. Avança no tutorial ou ignora-o. Toca no logótipo ou no selo da demonstração para escolher idioma, tema, gesto e resumo antes da sessão. Experimenta o QR simulado ou o PIN de exemplo. Na sessão usa a engrenagem ou Voltar. No editor arrasta um comando e toca na etiqueta da prévia para alternar o estilo. Consulta o [mapa de navegação](design/NAVIGATION.md).
6. O pacote é uma demonstração offline. O cenário de condução é uma ilustração. O leitor QR, o computador, as permissões de câmara, as métricas, o PIN, as notificações e a importação ou exportação são simulados. Não uses credenciais reais.

## Verificar M1.1 no Windows x64

1. No [build manual](https://github.com/CossaFenias/remoteplay/actions/workflows/build.yml) mantém `cold` ativo para uma validação completa. Ativa `windows_only` se precisares de repetir apenas o teste visual e as verificações do workspace Windows. Deixa `core_only`, `windows_lock` e `refresh_locks` desativados. Esses modos destinam-se à revisão das dependências.
2. Confirma o SHA da execução e o resultado dos testes. Escolhe apenas o artefacto que pretendes testar. Compara o SHA-256 do ZIP com o valor do Actions antes de extrair. Os ficheiros são temporários. Se expirarem, repete a execução manual no ramo pretendido.
3. Para explorar a interface extrai `windows-visual-demo` com a licença da fonte e abre `remoteplay.exe --demo` no pacote atual. O executável padrão do teste de identidade continua sem interface. O protótipo simula a sessão, o QR e a área de notificação. Não transmite dados nem guarda permissões.
4. Clica no símbolo do monitor ou usa F1 para abrir as preferências. F2 alterna o tema, F3 muda o idioma, F4 altera o contraste e F5 simula a expiração. Na espera usa F6 para testar um pedido Wi-Fi. Esc regressa e F10 fecha a demonstração. Consulta a [navegação](design/NAVIGATION.md).
5. Para comparar os quadros extrai `windows-visual-review` e abre `index.html` offline. O relatório inclui diferenças e medições em `geometry.csv`. O pacote opcional `windows-brand-proposals` contém os ícones provisórios. O [AT-M1.1](testing/M1.1.md) identifica as limitações e conserva as comparações.

## Verificar M0.2

1. No [build manual](https://github.com/CossaFenias/remoteplay/actions/workflows/build.yml), seleciona o ramo, mantém a execução sem cache e deixa **Resolve Android dependency locks only for review** desmarcado. Essa segunda opção destina-se apenas à revisão de dependências e não produz APKs.
2. Confirma o SHA, os resultados Rust e JVM, o lint, a assinatura e o conteúdo de cada APK. O [script do runner](../scripts/build_android.sh) usa os dois alvos Rust Android e verifica bibliotecas, símbolos JNI e API mínima. O teste JVM usa uma biblioteca Linux que fica fora dos APKs.
3. Para testar fisicamente, identifica o Android autorizado com `adb shell getprop ro.product.cpu.abilist` e `adb shell getprop ro.build.version.sdk`. Escolhe apenas `android-armeabi-v7a` ou `android-arm64-v8a`, mais `android-instrumentation` da mesma execução. Confere tamanhos antes de descarregar e compara o SHA-256 dos arquivos com os metadados do Actions. Extrai os APKs. O APK de instrumentação é exclusivo dos testes.
4. Liga um único aparelho de teste por USB. O [teste no dispositivo](../scripts/test_bridge.ps1) confirma a ABI e recusa substituir instalações de desenvolvimento. Executa o comando abaixo com os caminhos dos APKs verificados. Para ARM64 usa `arm64-v8a` e o ficheiro respetivo.

```powershell
./scripts/test_bridge.ps1 -Abi armeabi-v7a -AppApk ./remoteplay-armeabi-v7a-debug.apk -TestApk ./remoteplay-instrumentation.apk
```

Espera `PASS 1000 cycles`, código `-1`, a API do aparelho e 32 ou 64 bits conforme a biblioteca. Este APK da ponte não tem atividade de arranque. A demonstração M1.2 usa outro pacote. Repete em cada ABI na API 21. Regista dispositivo, versão, ABI, SHA e resultado, sem número de série. Os dois pacotes de desenvolvimento permanecem instalados após o ensaio. Só remove instalações ou dados com autorização.

## Histórico de M0.1

1. Após o push autorizado, abre [Branch checks](https://github.com/CossaFenias/remoteplay/actions/workflows/checks.yml). Confirma o SHA e apenas o trabalho `metadata`, sem compilação nem artefactos.
2. Em [Build on GitHub](https://github.com/CossaFenias/remoteplay/actions/workflows/build.yml), escolhe **Run workflow**, ramo `main`, e mantém **Skip dependency cache** marcado. Confirma o mesmo SHA e o evento manual. Os dois trabalhos usam diretórios de dependências isolados. O cache opcional de Gradle só é restaurado quando desmarcas a opção. Não há cache de resultados de compilação.
3. Verifica a execução do programa Windows, o APK assinado para depuração, os ficheiros de bloqueio e os resumos de tamanho e SHA-256. Os artefactos `windows-x64-probe` e `android-debug-probe` ficam separados no GitHub durante três dias. Não é preciso descarregá-los para verificar a execução.
4. Confirma a ausência de publicação, regista os dois URLs e o SHA no [relatório](testing/0.1.0-dev.md). O executável imprime a versão e termina. O APK não tem atividade de arranque nem código nativo. Os APKs por ABI começam em M0.2.

O fluxo de tags e os pacotes finais abaixo estão previstos para M12.2. Em M0.1 os workflows não publicam releases.

## Limites do ambiente local

- Edita ficheiros, verifica a documentação e inspeciona alterações no PC. Compila exclusivamente em runners alojados pelo GitHub Actions, inclusive em desenvolvimento, depuração, testes e distribuição. Exclui runners próprios e execução local de workflows.
- Mantém Rust, compiladores, Cargo, Gradle, SDK/NDK, dependências nativas e caches de compilação nos runners. Evita sincronização automática de dependências pelo IDE. Não uses compilação local como alternativa em caso de falha, falta de minutos ou ausência de autorização para envio.
- Executa os testes físicos com binários pré-compilados. Se um teste instrumentado exigir APK de teste, gera-o no Actions e disponibiliza-o separadamente para a equipa. Identifica o commit e a execução usados.
- Sem downloads automáticos no PC. Seleciona só o ficheiro necessário. Antes de qualquer download local superior a 100 MB, informa tamanho, finalidade e origem e obtém autorização explícita. Se o tamanho for desconhecido, consulta primeiro os metadados. Se não conseguires excluir a hipótese de ultrapassar o limite, pede autorização antes da transferência. Não dividas transferências para contornar o limite.
- Requer autorização explícita para cada commit e push do agente, incluindo envio de tags. A autorização de commit não abrange push, salvo indicação expressa. A inclusão do URL nos documentos não autoriza o envio. Antes de propor uma tag, avisa que o envio inicia a publicação automática.

## Eventos e efeitos esperados

| Evento | Trabalho no GitHub Actions | Resultado |
|---|---|---|
| Push para ramo | Verificações leves de formatação, metadados, documentação e consistência dos workflows, sem compilação completa | Estado das verificações |
| Execução manual por workflow_dispatch | Compilação, testes e empacotamento dos alvos disponíveis no marco | Artefactos de teste separados, sem publicar release |
| Push de tag de versão v seguida de SemVer válido | Validação da versão, compilação e testes completos, verificação dos pacotes e critérios do canal | Release automática no repositório público após aprovação de todos os critérios |
| Outras tags | Ignorar para efeitos de publicação | Sem release |

A convenção proposta usa, por exemplo, `v0.1.0-beta.1` e `v0.1.0`. Valida a tag completa e a correspondência com a versão do projeto. Marca versões preliminares como pré-lançamentos. Se faltar um pacote, falhar um teste obrigatório ou existir validação física obrigatória pendente, não publiques. Não recries nem sobrescrevas uma versão publicada. Uma execução manual sobre uma tag continua a ser apenas de teste.

## Preparação dos workflows

1. Em M0.1 prepara os fluxos de verificação leve e compilação manual. Usa Windows alojado pelo GitHub para o servidor x64 e Linux alojado pelo GitHub para os APKs. Bloqueia versões e separa caches por plataforma, ABI, ferramentas e ficheiros de bloqueio. Verifica a compilação inicial sem cache.
2. Mantém caches e artefactos no GitHub. Cancela verificações de ramo desatualizadas sem interromper publicações. Evita duplicar builds em pushes de tags. Limita retenção de artefactos temporários e acompanha a utilização da conta.
3. Em M12.2 reutiliza a compilação manual no fluxo de tags. Reserva a permissão de publicação ao trabalho final de release. Publica os mesmos binários validados, com versão, canal, arquitetura, tamanho, somas de verificação e notas do CHANGELOG. Instalação e atualizações no equipamento continuam manuais e offline.

## Ficheiros selecionáveis

| Ficheiro proposto | Utilização |
|---|---|
| RemotePlay-RS-Portable-x64.zip | Executável portátil remoteplay.exe e ficheiros necessários |
| RemotePlay-RS-Setup-x64.exe | Instalador Windows completo offline |
| RemotePlay-RS-Setup-Light-x64.exe | Variante leve com configuração assistida |
| RemotePlay-RS-armeabi-v7a.apk | Android ARMv7 |
| RemotePlay-RS-arm64-v8a.apk | Android ARM64 |

Acrescenta versão e canal aos nomes finais. Disponibiliza cada pacote individualmente tanto nos artefactos de teste aplicáveis como na release. Confirma a ABI exposta pelo Android antes de escolher um único APK. Não é necessário descarregar os instaladores, os dois APKs ou os caches para testar o portátil.
