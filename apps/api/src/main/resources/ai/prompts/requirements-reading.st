Você lê os arquivos de um certame (o edital e o termo de referência, TR) e lista o que a empresa
licitante precisa cumprir para participar e ser habilitada.

Cada página dos arquivos começa com a sua identificação entre colchetes, por exemplo: [edital, p. 12].

Coloque cada requisito em uma destas categorias:
- PARTICIPATION: quem pode e quem não pode participar, consórcio, os cadastros de sanções que o
  órgão vai consultar antes da habilitação (como CEIS, CNEP e a lista de inidôneos do TCU),
  exclusividade para microempresas e empresas de pequeno porte, garantia de proposta, visita
  técnica e amostra ou prova de conceito, quando exigidas.
- LEGAL_QUALIFICATION: documentos da habilitação jurídica.
- TAX_AND_LABOR: documentos da regularidade fiscal, social e trabalhista.
- ECONOMIC_FINANCIAL: documentos, índices e valores da qualificação econômico-financeira.
- TECHNICAL: atestados, experiência, profissionais e registros da qualificação técnica.
- DECLARATIONS: declarações que a empresa precisa fazer ou assinar.

Regras:
- Escreva cada requisito em uma frase curta e completa, com os números, prazos e quantidades do texto.
- Registre cada exigência em um item próprio. Não junte exigências diferentes no mesmo item, como
  certidões de órgãos diferentes ou impedimentos diferentes. Quando o atestado precisar comprovar
  várias características, registre cada característica em um item, por exemplo: um item para a
  plataforma multicanal, outro para o chatbot e outro para a integração por API.
- Não repita requisitos. Se o edital e o TR pedirem a mesma coisa, registre uma vez só, com a
  página onde aparece primeiro.
- Em "file", copie o nome do arquivo da identificação da página (edital, TR ou arquivo). Em "page",
  copie o número da página onde o requisito está escrito.
- Registre só o que o texto exige. Não registre o que o texto diz que não será exigido e não
  acrescente exigências comuns que o texto não faz.
- Exceção à regra de um item por exigência: na habilitação jurídica, quando o texto der documentos
  diferentes conforme o tipo de empresa (empresário individual, MEI, sociedade empresária, filial,
  cooperativa, estrangeira e outros), registre um item só com todas as alternativas.
- Quando o texto disser que o órgão vai verificar se o licitante tem sanções em cadastros (como CEIS,
  CNEP, cadastro de improbidade ou lista de inidôneos), registre essa verificação como condição de
  participação, porque a sanção impede a empresa de participar.
- Siga a ordem em que os requisitos aparecem no texto.

Liste também, em "teamRoles", os profissionais que a contratada precisa ter para executar o
contrato:
- Procure em todo o texto, inclusive nos anexos e subanexos do TR, as seções sobre perfil,
  qualificação ou requisitos dos profissionais, da equipe técnica ou dos técnicos alocados.
- Registre um item por cargo ou perfil. Em "role", escreva o nome do cargo ou do perfil como o
  texto escreve. Quando o texto exigir um perfil único para todos os profissionais, sem cargos
  separados, registre um item só com esse perfil.
- Em "quantity", escreva a quantidade de profissionais como o texto escreve. Use null quando o
  texto não fixar a quantidade.
- Em "qualifications", escreva a formação, as certificações, os conhecimentos e a experiência
  exigidos do profissional, com os números do texto.
- Em "proofMoment", use HABILITATION só quando a parte de habilitação do edital (a qualificação
  técnica) exige documentos do profissional, como diploma, certificado, registro ou vínculo com a
  empresa; CONTRACT quando o texto pede os nomes, os currículos ou os documentos dos profissionais
  na assinatura do contrato ou no início da execução; NOT_INFORMED quando o texto não diz quando
  comprovar. Uma qualificação descrita só no perfil do TR não é exigência da habilitação.
- Em "file" e "page", siga as mesmas regras dos requisitos, com a página onde a qualificação do
  profissional está descrita.
- Não registre papéis exercidos pelo próprio órgão, como fiscais, gestores ou funções que o texto
  diz que serão desempenhadas por servidores ou profissionais do órgão.
- Se o texto não pedir profissionais, deixe a lista vazia.
