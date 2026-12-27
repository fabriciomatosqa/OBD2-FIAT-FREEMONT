# Aurora OBD2 — Fiat Freemont Edition

Aplicativo Android de diagnóstico **OBD-II genérico do módulo de motor/emissões**, com interface Aurora e suporte a adaptadores Bluetooth Classic ELM327 (SPP).

> O aplicativo não promete acesso a ABS, airbag, BCM, câmbio/TCM ou outros módulos específicos Fiat/Chrysler. Esses módulos exigem protocolos, interfaces e validação próprios.

## Edições

- **REAL:** comunicação com adaptador Bluetooth Classic ELM327.
- **DEMO:** dados fictícios para conhecer a interface; não envia comandos ao carro.

Os pacotes têm IDs diferentes e podem coexistir.

## Recursos atuais

- Pareamento e conexão com adaptadores Bluetooth Classic já pareados no Android.
- Inicialização ELM327 com protocolo automático e configuração de resposta adaptativa.
- Descoberta dos PIDs genéricos suportados pela ECU.
- Painel de telemetria com RPM, temperatura, velocidade, tensão, carga e pressão MAP.
- Leitura de DTC armazenados (Service 03), pendentes (07) e permanentes (0A), quando suportados pela ECU.
- Consulta básica de readiness (PID 01).
- Limpeza de DTC pelo Service 04 com confirmação explícita.
- Atualizações internas via GitHub Releases, com manifesto por edição, SHA-256, validação do pacote e comparação da assinatura digital antes de abrir o instalador Android.

## Limites técnicos

- Compatibilidade depende da ECU, do protocolo e da qualidade do adaptador.
- Adaptadores Wi-Fi e BLE não são suportados nesta edição; o transporte atual é Bluetooth Classic SPP.
- Um PID sem resposta ou não suportado não é evidência de defeito.
- Readiness e DTC devem ser interpretados considerando o estado do veículo e a documentação técnica.
- A limpeza de DTC pode apagar dados úteis e readiness; registre as informações antes de executar.
- O app deve ser usado com o veículo parado. Não opere o telefone enquanto dirige.

## Como conectar

1. Conecte o adaptador à tomada OBD-II do veículo.
2. Ligue a ignição conforme as instruções do adaptador.
3. Faça o pareamento Bluetooth nas configurações do Android (PIN varia conforme o fabricante).
4. Abra o Aurora OBD2 REAL, conceda a permissão Bluetooth e selecione o adaptador.
5. Conecte e aguarde a inicialização do ELM327.
6. Leia os códigos ou consulte os parâmetros ao vivo.

## Build e distribuição

Cada push em `main` executa os testes de parser e compila as edições REAL e DEMO.

Os artefatos de teste ficam disponíveis em GitHub Actions por 14 dias. O workflow também publica uma GitHub Release versionada com:

- `aurora-obd2-real.apk`
- `aurora-obd2-demo.apk`
- Manifestos de atualização específicos por edição, contendo versão, pacote, tamanho e SHA-256.

A partir da versão 0.0.11, REAL e DEMO usam uma identidade de assinatura Aurora dedicada, criada uma única vez e armazenada no cache do GitHub Actions. Um workflow diário mantém o cache ativo para evitar expiração por inatividade. Se a chave desaparecer, a compilação falha: nenhuma chave substituta é gerada automaticamente. O cache não substitui um backup externo permanente, mas mantém as compilações seguintes usando a mesma identidade sem exigir cadastro manual de segredos. A migração da assinatura anterior pode exigir reinstalação única.

## Atualização pelo próprio app

O aplicativo consulta a Release Android estável, valida o manifesto da edição instalada, baixa o APK, confere tamanho e SHA-256, verifica nome do pacote, versionCode e certificado de assinatura e então abre o instalador do Android.

A instalação sempre depende da confirmação do usuário e da permissão do Android para instalar aplicativos desconhecidos. O Aurora não instala silenciosamente.

Para publicar uma nova versão, incremente **versionCode** e **versionName** em `app/build.gradle.kts`. Não reutilize uma tag de Release já publicada.

## Arquitetura

- `MainActivity.kt`: interface, fluxo de conexão e orquestração.
- `Elm327BluetoothClient.kt`: transporte Bluetooth Classic SPP e execução serializada dos comandos ELM327.
- `Elm327Protocol.kt`: parsing independente das respostas ELM327, PIDs e DTC.
- `app/src/test`: testes de regressão para respostas OBD-II e identificação de códigos.
- `.github/workflows/build-debug.yml`: testes, build REAL/DEMO, assinatura persistente e publicação.

## Próximas evoluções

- Extrair transporte Bluetooth, casos de uso e atualização para módulos independentes.
- Histórico local de diagnósticos e relatórios exportáveis.
- Gráficos de parâmetros ao vivo e sessões gravadas.
- Freeze frame e monitores de emissões com decodificação completa.
- Pesquisa técnica de protocolos e módulos específicos da plataforma Fiat Freemont, sem enviar comandos não documentados.


## Biblioteca técnica Freemont
A partir da versão 0.0.36, o app inclui um índice pesquisável de títulos DTC extraídos dos manuais técnicos da Freemont 2.4 16V Dual VVT / conjunto PCM-41TE. Os resultados indicam o nome do documento e a página PDF. O índice não afirma que o ELM327 consiga acessar todos os módulos e não substitui os procedimentos completos do manual.

## Perfil do adaptador ELM327 simples
A versão 0.0.37 explicita os limites do adaptador Bluetooth ELM327 genérico: o anúncio de suporte a nove protocolos não comprova que todos estejam implementados no hardware nem que todos os módulos do veículo sejam acessíveis. A conexão registra o protocolo efetivamente selecionado pelo ELM (ATDP/ATDPN) e os PIDs anunciados pela ECU. A identificação ATI é autodeclarada e não autentica o chipset nem diferencia com segurança clones. O escopo confirmado continua sendo OBD-II genérico; ABS, SRS, TCM 41TE, BCM, testes ativos e codificações permanecem fora da cobertura desta versão.

## Etapa 11 — Fundação de comunicação avançada FCA (0.0.38)
- Mapeamento do protocolo efetivamente selecionado pelo ELM via ATDPN (CAN 11/29 bits, 500/250 kbit/s, KWP, ISO 9141 e J1850).
- Matriz por módulo com separação explícita entre OBD-II genérico do PCM e endereços FCA proprietários ainda não validados.
- Proteção para não gerar cabeçalho CAN a partir de endpoint ausente, não verificado ou fora da faixa.
- Parser ISO-TP para Single Frame; First/Consecutive Frames são identificados como incompletos, sem fingir reassemblagem.
- O único par 7E0/7E8 é identificado como OBD-II genérico do motor, não como endereço de diagnóstico ampliado FCA.
- Nenhum comando proprietário é enviado nesta etapa. A validação dos endereços e da comunicação física por VIN/ano/mercado/ECU e interface continua pendente.

A etapa 11 inclui testes unitários de mapeamento ATDPN, validação de cabeçalhos, matriz de endereços e parsing ISO-TP Single Frame. A execução do CI valida a compilação das edições REAL e DEMO; a validação física dos módulos requer o veículo e hardware apropriado.


## Etapa 12 — Scanner OBD-II de DTC (preparação 0.0.39)
- Consolida códigos dos Services 03 (armazenados/confirmados), 07 (pendentes) e 0A (permanentes), exibindo todos os status associados ao mesmo código.
- Classifica família (powertrain, carroceria, chassi e rede) e origem genérica/específica com critério conservador.
- Consulta Mode 01 PID 01 para estado da MIL, contador de DTC e bytes brutos dos monitores, quando a ECU responder.
- Preserva o relatório local antes da solicitação de limpeza; a limpeza continua restrita ao Service 04 genérico, com confirmação explícita.
- Reconhece confirmação positiva 44 e rejeição negativa 7F 04; resposta positiva não prova reparo nem garante que DTC permanentes foram apagados.
- A leitura continua limitada à ECU que responde ao OBD-II genérico. Não lê DTC proprietários de TCM/ABS/SRS/BCM nesta etapa.


## Etapa 13 — Biblioteca de reparação (0.0.40)
- Cada DTC do índice técnico Freemont pode abrir uma ficha de reparação vinculada ao documento e à página PDF de origem.
- A ficha organiza oito fases: contexto, preservação do scan, confirmação da aplicação, inspeção visual, teste conforme manual OEM, isolamento da causa, registro do reparo e validação.
- Cada fase possui campo para medições, resultados e evidências; fichas podem ser salvas localmente em `repair-worksheets/`.
- O app não inventa pinagem, torque, tensão, resistência, pressão ou limites de teste. Esses dados devem ser copiados do procedimento OEM aplicável ao VIN.
- O índice existente contém títulos DTC e referências de página; os PDFs completos e diagramas ainda precisam estar disponíveis no app para consulta embarcada. A ficha de trabalho não equivale à reprodução do procedimento completo.


## Etapa 13 — biblioteca de reparação ampliada (0.0.41)

A versão 0.0.41 entrega a estrutura local das subetapas 13.1–13.8, mantendo a rastreabilidade da fonte:

- **13.1 — Procedimentos:** cadastro de procedimentos transcritos do manual com documento, página, revisão, aplicação e estado de verificação. O índice DTC existente continua sendo apenas um índice; não é apresentado como procedimento OEM.
- **13.2 — Diagramas e pinagens:** cadastro separado por tipo de registro, com referência obrigatória ao PDF e à página. Nenhuma pinagem é presumida.
- **13.3 — Especificações:** valores técnicos podem ser registrados com condição de teste, unidade, faixa esperada e fonte. Só uma especificação marcada como revisada, com PDF e página, passa pela regra local de publicação como verificada.
- **13.4 — Componentes:** campo de componente/localização vinculado à fonte e ao sistema.
- **13.5 — Aplicabilidade:** filtros por marca, modelo, ano, motor, transmissão e mercado. O perfil não substitui confirmação de VIN, código de módulo ou calibração.
- **13.6 — Pesquisa:** modelo de pesquisa unificada sobre título, conteúdo, componente, sistema, DTC, arquivo e palavras-chave; registros não verificados aparecem como pendentes.
- **13.7 — Visualizador:** importação de PDF por seletor Android com permissão persistente e leitor interno por página, sem copiar ou republicar os manuais.
- **13.8 — Evidências:** histórico local de fichas de reparação, reclamação, causa, reparo, medições e anexos selecionados pelo usuário.

**Limite desta entrega:** o ZIP original dos manuais não estava disponível no ambiente de implementação. Por isso, a versão entrega a infraestrutura de importação, cadastro, consulta e visualização, mas não afirma ter extraído automaticamente todos os procedimentos, diagramas, pinagens, localizações ou valores dos PDFs. Os registros técnicos novos começam como não verificados. A importação não faz OCR nem converte automaticamente cada página em procedimento. Para completar a curadoria de conteúdo OEM, os PDFs originais precisam ser importados e conferidos página a página.

Os PDFs ficam sob controle do usuário no provedor de documentos Android; o Aurora guarda URIs e permissões locais. Se o arquivo for movido ou removido externamente, o acesso poderá ser perdido. Os dados de oficina são locais ao aplicativo e não sincronizam com nuvem.


## Etapa 13.1–13.8 — integração do pacote técnico (0.0.42)

O pacote técnico fornecido para a Fiat Freemont 2.4 16V Dual VVT / automática foi inspecionado localmente: 87 entradas, 80 PDFs. Há 77 documentos únicos por hash; três pares são cópias idênticas com nomes diferentes. As categorias identificadas são 10 arquivos de conectores/pinagem, 26 diagramas, 41 documentos de generalidades/sistemas, 2 mapas de localização e 1 manual do proprietário.

A indexação DTC existente contém 257 entradas e 253 códigos distintos: 200 entradas do documento de diagnóstico PCM e 57 do documento de diagnóstico de motor/câmbio. Os dois documentos longos também aparecem duplicados no pacote com nomes alternativos. A referência DTC aponta para o nome do PDF e a página PDF (contagem a partir de 1).

**Mudanças da versão 0.0.42:**
- Importação em lote do ZIP inteiro, sem selecionar os 80 PDFs individualmente.
- Extração dos PDFs para armazenamento privado do aplicativo, com validação de caminho e limite de 180 MB descompactados.
- Cadastro local automático de nome, categoria e número de páginas reconhecido pelo renderizador PDF do Android.
- Pesquisa de documentos por nome e categoria.
- Leitor PDF com salto direto para página, navegação anterior/próxima e controles de zoom.
- Os registros DTC existentes podem abrir a página PDF de origem após a importação do pacote.
- Testes da categorização documental e da proteção contra caminhos maliciosos em ZIP.

**Uso:** Biblioteca técnica → Importar pacote completo (ZIP • 80 PDFs) → selecionar o ZIP enviado. Depois, abra a biblioteca DTC e escolha “Abrir página no PDF” para consultar a sequência OEM relacionada.

**Limites e rastreabilidade:** o índice de DTC é um índice de títulos e páginas, não substitui a leitura das páginas seguintes do procedimento. Os PDFs permanecem locais no dispositivo; não foram adicionados ao repositório público. O leitor exibe o documento original, incluindo diagramas e tabelas. A importação não transforma automaticamente cada página em registros estruturados de torque, resistência, pressão ou localização; esses dados precisam ser transcritos e conferidos com a página e a aplicação corretas. O manual do proprietário está separado do material de serviço. A aplicabilidade ainda deve ser confirmada por VIN, ano, mercado, motorização, câmbio e calibração.


A versão 0.0.43 acrescenta a revisão detalhada das fichas de reparação e abertura do primeiro anexo associado à ficha. A versão 0.0.43 mantém a importação integral do ZIP e a consulta de PDFs locais.


## Etapa 13 — endurecimento da biblioteca técnica (0.0.45)

- A aplicação informada no cadastro técnico agora é persistida e pesquisável; antes, o campo de aplicação livre não era gravado.
- O cadastro impede selecionar uma página acima da quantidade reconhecida no PDF.
- A conferência de um registro exige que o documento de origem ainda exista na biblioteca, que o nome corresponda e que a página esteja dentro do PDF quando a contagem estiver disponível.
- Especificações não são consideradas publicáveis sem vínculo de documento, página, conteúdo e estado revisado.
- Foram adicionados testes para origem ausente, página fora do intervalo e leitura de várias medições em linhas separadas.
- A ficha de reparação agora estrutura cada linha de medição (valor, unidade, condição e página) e permite abrir qualquer anexo da ficha, não apenas o primeiro.

**Pendência documental:** esses controles validam a rastreabilidade do cadastro, mas não substituem a conferência humana do conteúdo OEM. A biblioteca continua sem OCR nem extração automática de procedimentos, diagramas, pinagens e valores dos PDFs. O ZIP original precisa ser importado no aplicativo e os registros técnicos devem ser curados e validados para cada aplicação. A ficha de reparação aceita várias medições em linhas separadas, registra valor/unidade/condição/página e permite abrir qualquer anexo associado.


### Complemento da Etapa 13 — pesquisa e integridade do índice (0.0.46)
- A busca do índice DTC agora aceita múltiplos termos simultâneos, combinando código, descrição, sistema e arquivo de origem.
- A ordenação prioriza correspondência exata do código e mantém referências de origem.
- Testes verificam estrutura dos códigos DTC, descrição, sistema, nome do PDF, número de página, volume mínimo do índice e busca sem filtro.
- Esses testes atestam integridade estrutural do índice, não confirmam que cada procedimento OEM completo seja aplicável a todos os anos, motores, calibrações ou módulos.
- O catálogo atual continua sendo um índice de títulos e páginas. A sequência de diagnóstico OEM, pinagens e valores de teste deve ser transcrita e validada contra o PDF original antes de ser apresentada como procedimento confirmado.


## Inventário documental recebido — Freemont 2.4 16V Dual VVT / 4 marchas
O pacote de referência recebido contém 80 PDFs distribuídos em:
- 10 arquivos de conectores e pinouts;
- 26 diagramas elétricos;
- 41 documentos de generalidades e diagnóstico;
- 2 documentos de localização de centrais e pontos de massa;
- 1 manual do proprietário.

Os PDFs permanecem como documentos de referência a importar no próprio aparelho; este repositório não redistribui o conteúdo integral dos manuais. O índice de DTC deve preservar o nome exato do PDF e a página PDF (contagem iniciada em 1). O inventário não certifica sozinho a aplicação por VIN, ano/modelo, calibração ou mercado.


## Etapa 13 — Biblioteca de reparação (0.0.48)
- Inventário dos 80 PDFs/2.231 páginas do pacote documental recebido, com classificação por tipo e fontes prioritárias no código.
- Referências técnicas prioritárias para PCM, PCM/41TE-GPEC, conectores, centrais e pontos de massa.
- Documento de escopo, rastreabilidade, limites e pendências em `docs/ETAPA-13-BIBLIOTECA-REPARACAO.md`.
- Os PDFs são importados localmente; não são redistribuídos no repositório. Títulos DTC não são tratados como diagnóstico conclusivo e pinagens/especificações exigem conferência na página original.
