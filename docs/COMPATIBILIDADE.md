# Compatibilidade Fiat Freemont e Dodge Journey

## Objetivo
Cobrir as variantes por ano-modelo, motor, câmbio, mercado e tração. A cobertura deve ser validada por módulo e função, não apenas pelo nome do veículo.

## Estado atual (0.0.9)
- Leitura de DTC genéricos de motor/emissões: disponível quando suportada pela ECU.
- Limpeza genérica de emissões: disponível mediante confirmação; pode apagar dados de diagnóstico e monitores.
- DTC permanentes: a ECU determina quando são removidos.
- Demais módulos e funções específicas: não implementados ou não validados.
- Adaptador atual: Bluetooth Classic ELM327; a compatibilidade depende do veículo e do adaptador.

## Matriz a validar
| Família | Variantes | Estado |
|---|---|---|
| Freemont | anos, mercados, motores 2.4, diesel e V6 conforme mercado; câmbios e tração | a validar |
| Journey | gerações e anos, motores 2.4, 2.7 e V6 conforme mercado; câmbios e tração | a validar |

Não presumir que todas as combinações existam em todos os mercados. Confirmar por documentação e veículo.

## Módulos desejados
Motor, transmissão, ABS/estabilidade, airbag, carroceria, painel, climatização, direção e tração quando equipados.

## Requisitos de implementação
1. Identificar veículo e módulos presentes sem confundir ausência de resposta com ausência de falha.
2. Ler e registrar códigos, estado, origem e dados associados disponíveis.
3. Traduzir códigos somente com documentação confiável; exibir código original quando desconhecido.
4. Permitir limpeza apenas quando a função for documentada e suportada, com confirmação e registro prévio.
5. Reler e informar falhas remanescentes; não afirmar que apagar um código reparou o veículo.
6. Testar cada combinação de veículo, módulo, interface e função antes de marcá-la como validada.

## Segurança e limitações
Não enviar comandos específicos não documentados. Não executar programação, codificação, calibração ou acionamento de componentes como parte da limpeza de falhas. Sistemas críticos exigem procedimentos de serviço e validação profissional. O acesso pode exigir interface automotiva compatível e procedimentos autorizados do fabricante. Não há garantia de acesso a todos os módulos com um ELM327.

## Referências
- Documentação oficial de serviço Stellantis/wiTECH e manuais específicos por ano e mercado.
- Testes em veículos reais e documentação de compatibilidade do fabricante da interface.

## Desenvolvimento 0.0.10 (não validado em veículo)
- Relatório local das leituras genéricas 03, 07 e 0A, com distinção de resposta ausente e resposta reconhecida.
- Histórico local e exigência de relatório salvo antes da limpeza genérica.
- Não há implementação de varredura específica por módulo ou por ano nesta versão. A limpeza 04 continua sendo genérica, não por módulo.
- Próxima etapa: obter documentação de serviço por variante, interface compatível e validar leitura/limpeza em veículos reais. Não enviar comandos proprietários sem documentação.
