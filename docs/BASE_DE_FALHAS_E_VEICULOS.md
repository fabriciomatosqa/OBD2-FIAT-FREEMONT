# Base de falhas e matriz de veículos — Aurora OBD2

## Escopo desta entrega

A versão 0.0.13 introduz seleção local de marca, modelo, ano-modelo e motorização para Fiat Freemont e Dodge Journey. A seleção é anexada aos relatórios e identifica o contexto do veículo escolhido.

O banco inicial contém descrições genéricas OBD-II com sintomas, causas possíveis e verificações orientativas. Ele não é uma reprodução integral de manuais técnicos nem um catálogo OEM completo.

## Matriz de aplicações cadastradas

- Fiat Freemont: 2011–2016; 2.4 gasolina, 2.0 MultiJet diesel e 3.6 V6 em mercados selecionados.
- Dodge Journey: 2009–2020; 2.4 gasolina, 2.7 V6 em anos iniciais, 3.6 V6 e 2.0 CRD/MultiJet diesel europeu.

A disponibilidade exata depende do país, ano-modelo, versão, tração, transmissão e VIN. A matriz serve para filtrar candidatos, não para homologar a configuração de um veículo específico.

## Fontes consultadas

1. Haynes — Fiat Freemont 2011–2016, lista de motores e códigos OBD: https://uk.haynes.com/pages/odb-fault-codes-car-fiat-freemont-2011-2016
2. Haynes — Dodge Journey JC 2009–2020, aplicações por motor/ano/combustível/câmbio: https://eu.haynes.com/en-de/products/dodge-journey-jc-2009-to-2020-haynes-online-diagnostics-service-guide
3. Haynes — Dodge Journey 2011–2020, motores cobertos: https://us.haynes.com/products/dodge-journey-2011-2020-haynes-repair-manual
4. FCA/Stellantis — especificações oficiais Dodge Journey 2019: https://www.stellantisfleet.com/content/dam/fca-fleet/na/fleet/en_us/shopping-tools/brochures-literature/docs/2019_FBG_Final.pdf
5. Stellantis Technical Information — documentação oficial, diagnósticos DTC guiados, diagramas, boletins e dados de reparação (acesso por assinatura): https://www.technicalinformation.fiat.com/tech-info-web/web/easyAccess.do
6. Stellantis Independent Operator Portal — acesso à Service Library e seleção por VIN, marca/modelo/motor ou ano/modelo/motor: https://www.stellantisiop.com/iop/app/landing/standard_access
7. Haynes — explicação das famílias P/B/C/U, diferenças entre códigos genéricos e específicos e cautela contra troca de peças baseada apenas no código: https://uk.haynes.com/pages/odb-fault-codes-car

## Regras de qualidade e segurança

- P0xxx genérico só recebe interpretação genérica quando o significado é padronizado.
- P1xxx e códigos reservados/específicos exigem fonte de fabricante ou documentação técnica compatível. Não inferir significado por semelhança.
- Código DTC é uma pista de diagnóstico, não confirmação de peça defeituosa.
- P0700 é apenas indicação de que o módulo de transmissão armazenou falhas; é necessário ler os DTCs do TCM.
- A leitura atual via ELM327 usa serviços OBD-II genéricos do trem de força/emissões. A presença de códigos C/B/U no banco não significa que o adaptador/app consiga consultar ABS, airbag, BCM ou outros módulos.
- O comando genérico de limpeza não repara a causa e pode apagar dados de freeze-frame/readiness. A limpeza de módulos OEM não está habilitada nesta versão.
- Procedimentos de reparo, torques, pinagem, reprogramação e codificação devem vir de informação técnica oficial para VIN/configuração.

## Próximas etapas para ampliar a base

1. Ingerir e normalizar tabelas genéricas SAE completas, respeitando a licença e a versão da norma.
2. Adicionar códigos OEM Fiat/FCA e Dodge/Chrysler por módulo, ano, motor e transmissão com fonte rastreável.
3. Incorporar boletins técnicos (TSB), campanhas/recalls e procedimentos de diagnóstico, sem copiar conteúdo protegido.
4. Criar matriz de capacidade real por adaptador/protocolo: leitura, dados ao vivo, freeze-frame, teste ativo e limpeza.
5. Validar os perfis com VINs de teste e veículos reais antes de marcar qualquer aplicação como confirmada.

