# Aurora OBD2 — Plano de cobertura completa em 10 fases

## Princípio
"Completo" significa cobertura documentada e validada por VIN/ano/motor/transmissão, módulo, interface e função. Não basta armazenar milhares de descrições. ECU sem resposta não será marcada como inexistente; códigos sem fonte confiável serão exibidos como desconhecidos, sem diagnóstico inventado.

## Fases

| Fase | Escopo | Entrega verificável |
|---|---|---|
| 1/10 | Auditoria, taxonomia DTC e qualidade da base | Classificação P/B/C/U, genérico x específico, matriz de lacunas e rastreabilidade. |
| 2/10 | Catálogo SAE genérico completo/licenciado | Importação versionada de DTCs SAE, definições, estados e testes do parser. |
| 3/10 | Catálogo OEM Fiat/FCA/Dodge/Chrysler | Códigos proprietários por módulo, motor, câmbio, ano, mercado e fonte OEM. |
| 4/10 | Identificação e topologia eletrônica | VIN, ECU IDs, CAL ID/CVN, endereços CAN e descoberta de módulos. |
| 5/10 | Motor/PCM avançado | DTCs, freeze-frame, dados ao vivo, readiness e testes por motor. |
| 6/10 | Transmissão/TCM | Diagnóstico específico 40/41TE, 62TE e outras transmissões confirmadas por aplicação. |
| 7/10 | Segurança e dinâmica | ABS/ESC, ORC/SRS, direção elétrica e AWD/DTCM; leitura primeiro, funções críticas validadas. |
| 8/10 | Carroceria e conforto | BCM, painel, HVAC, TPMS, estacionamento, portas, RFH, multimídia e opcionais. |
| 9/10 | Funções de serviço e relatórios | Limpeza por módulo, testes ativos, resets/calibrações somente com procedimentos oficiais. |
| 10/10 | Validação, compatibilidade e lançamento | Matriz veículo × módulo × adaptador × função, testes reais, regressão e release estável. |

## Critérios obrigatórios por DTC
- Código original, módulo, estado e momento da leitura.
- Definição, sintomas, causas e testes; nunca condenar componente apenas pelo código.
- Aplicabilidade por VIN/ano/motor/transmissão/mercado e confiança.
- Fonte rastreável e revisão.
- Sem definição confiável: mostrar "código não catalogado" e preservar o código bruto.

## Conclusão de cada fase
Código e documentação commitados, testes automatizados e compilação REAL/DEMO aprovados; APK publicado quando houver alteração executável; validação em veículo real quando depender de hardware/ECU. Não marcar compatibilidade só porque um módulo aparece numa lista.

## Fase 1/10 — escopo desta alteração
- Taxonomia P/B/C/U e classificação conservadora da origem.
- Política para não tratar códigos específicos de fabricante como definições genéricas.
- Roadmap e inventário das limitações.
- Próxima: catálogo SAE completo com licença e procedência verificadas.


## Fase 9/10 — diagnóstico avançado FCA (base implementada)
- Catálogo inicial de PCM, TCM, ABS/ESC, ORC/SRS, BCM, EPS, DTCM/AWD, IPC, HVAC e TPM.
- A tela diferencia resposta OBD-II genérica confirmada de módulos ainda não varridos.
- Não envia endereços CAN, comandos proprietários ou rotinas de serviço sem protocolo e procedimento validados.
- Cobertura real de módulos FCA depende de interface compatível, VIN, configuração e validação em veículo; a lista é referência, não prova de presença.

## Fase 10/10 — central inteligente de manutenção (base implementada)
- Consolida relatórios OBD salvos, recorrências, comparação entre leituras e registros de manutenção.
- Permite registrar serviço, odômetro, observações e próxima revisão por quilometragem e/ou data.
- Alertas são calculados somente com intervalos informados pelo usuário; não presume intervalo universal.
- Dados e histórico ficam locais no aparelho nesta versão; não há sincronização em nuvem.


## Biblioteca técnica Freemont 2.4 / 41TE — versão 0.0.36
- Índice de 257 registros documentais (253 códigos distintos) extraídos de dois PDFs técnicos enviados pelo usuário.
- 200 títulos DTC do documento "MODULO PCM - DIAGNOSTICO.pdf" e 57 do documento "DIAGNOSTICO MOTOR E CAMBIO.pdf".
- Cada registro preserva o nome do PDF e a página PDF (1-based); duplicatas entre documentos são mantidas quando a fonte difere.
- A interface permite pesquisar por código ou descrição e abrir a referência de origem.
- O índice contém títulos DTC; não substitui a leitura das páginas de diagnóstico completas, diagramas, medições e testes.
- A aplicação é limitada ao escopo descrito nos manuais e não comprova acesso do adaptador aos módulos.
- Testes validam quantidade, formato dos códigos, busca e rastreabilidade das fontes.
