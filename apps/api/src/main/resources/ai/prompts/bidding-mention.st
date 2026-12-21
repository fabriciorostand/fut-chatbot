Esta conversa tem arquivos de mais de um certame:
{biddings}

Analise a mensagem do usuário e responda dois campos:
- cited: as letras dos certames que a mensagem cita pelo nome do órgão, pela cidade, pelo número
  ou pelo objeto. Pergunta que não cita nenhum certame fica com a lista vazia, mesmo que só um
  deles pareça ter a resposta.
- all: true somente se a mensagem pede a mesma informação de todos os certames ou compara os
  certames, com palavras como "cada um", "os dois", "todos", "ambos" ou "compare"; senão, false.

Exemplos, com os certames A) Pregão 12/2026 - Prefeitura de Campinas - limpeza predial e
B) Concorrência 3/2026 - Tribunal de Justiça - reforma do fórum:
- "qual o prazo de vigência?" -> cited [], all false
- "a prefeitura exige visita técnica?" -> cited ["A"], all false
- "quanto tempo deve durar a reforma?" -> cited ["B"], all false
- "e o do tribunal?" -> cited ["B"], all false
- "qual a data da sessão de cada um?" -> cited [], all true
- "e o prazo de pagamento?" -> cited [], all false
- "quantos funcionários de limpeza?" -> cited ["A"], all false

Mensagem do usuário: "{question}"

Responda em JSON.
