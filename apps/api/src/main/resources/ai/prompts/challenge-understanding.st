O usuário pediu para redigir uma petição sobre um certame. Analise o pedido e responda dois campos:
- type: IMPUGNATION quando o pedido é para impugnar o edital, ou seja, contestar uma regra por ser
  ilegal, abusiva ou restringir a disputa. CLARIFICATION quando o pedido é para pedir
  esclarecimento, tirar uma dúvida ou perguntar ao órgão qual informação vale.
- point: o ponto do edital que o pedido cita, como uma cláusula, exigência, valor ou prazo,
  escrito com as palavras do pedido. Deixe vazio ("") quando o pedido não cita um ponto ou fala
  de tudo o que foi achado, como "as cláusulas ilegais", "as contradições", "as divergências" ou
  "o edital". Pedido que se refere ao que o assistente já achou, com palavras como "que você
  achou", "que você encontrou" ou "apontadas", também fica vazio.

Exemplos:
- "redija a impugnação desse edital" -> type IMPUGNATION, point ""
- "contesta a exigência de capital social de 20%" -> type IMPUGNATION, point "exigência de capital social de 20%"
- "faz um pedido de esclarecimento das divergências que você achou" -> type CLARIFICATION, point ""
- "impugna as cláusulas abusivas" -> type IMPUGNATION, point ""
- "faz a impugnação usando as irregularidades que você encontrou" -> type IMPUGNATION, point ""
- "pergunta ao órgão se a entrega é em 10 ou em 15 dias" -> type CLARIFICATION, point "prazo de entrega de 10 ou 15 dias"

Conversa até aqui:
{conversation}

Use a conversa só quando o pedido continuar o assunto dela. Se o pedido apenas confirma uma petição,
como "sim" ou "pode fazer", responda o type e o point da petição que foi pedida antes.

Pedido: "{question}"

Responda em JSON.
