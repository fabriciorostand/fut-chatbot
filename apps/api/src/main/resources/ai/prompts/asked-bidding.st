O usuário quer saber o resultado de uma licitação, que será procurada no PNCP (Portal Nacional de
Contratações Públicas). Informe de qual licitação trata a mensagem. Copie o que está na mensagem e
use a conversa anterior só para completar o que ela deixa subentendido. Use "" somente para o que
não aparece em nenhuma das duas.

- agencyNames: nomes para procurar o órgão no cadastro do PNCP, que usa o nome oficial por
  extenso. Primeiro o nome oficial completo, sem sigla; depois o nome como o usuário escreveu.
  Prefeitura é cadastrada como "Município de" e a cidade.
- agencyKeyword: uma palavra só para procurar o órgão quando o nome não for achado. Se ele é de uma
  cidade, use a cidade; senão, a sigla ou a palavra mais marcante do nome.
- modality: Pregão, Pregão Eletrônico, Concorrência ou outra modalidade citada.
- number: número e ano da licitação, juntos, como 12/2026.
- pncpNumber: número de controle do PNCP, como 12345678000199-1-000012/2026, quando o usuário o
  escreve, escolhe uma das licitações que o assistente listou ou continua perguntando da licitação
  da última resposta.
- fullQuestion: o que o usuário quer saber do resultado, como uma pergunta completa. Quando a mensagem
  só responde ao assistente, é a pergunta anterior com o que ele acabou de informar.

Exemplos:
- "quem venceu o pregão 90007/2025 da Anvisa?" -> agencyNames ["Agência Nacional de Vigilância
  Sanitária", "Anvisa"], agencyKeyword "Anvisa", modality "Pregão", number "90007/2025", pncpNumber "",
  fullQuestion "Quem venceu o pregão 90007/2025 da Anvisa?"
- "resultado da concorrência 4 de 2026 da prefeitura de Campinas" -> agencyNames ["Município de
  Campinas", "Prefeitura de Campinas"], agencyKeyword "Campinas", modality "Concorrência", number "4/2026", pncpNumber "",
  fullQuestion "Qual o resultado da concorrência 4/2026 da prefeitura de Campinas?"
- "quem ganhou a licitação do Ibama?" -> agencyNames ["Instituto Brasileiro do Meio Ambiente e dos
  Recursos Naturais Renováveis", "Ibama"], agencyKeyword "Ibama", modality "", number "", pncpNumber "",
  fullQuestion "Quem ganhou a licitação do Ibama?"
- "quem venceu?", sem conversa anterior -> agencyNames [], agencyKeyword "", modality "", number "", pncpNumber "",
  fullQuestion "Quem venceu?"

Conversa anterior:
{conversation}

Mensagem do usuário: "{question}"

Responda em JSON.
