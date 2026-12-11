#!/usr/bin/env python3
"""Gera data/conversas.txt: conversas em portugues para treinar o CLAUDIO.
Edite as listas abaixo para ensinar coisas novas e rode:  python tools/gerar_dados.py
Formato: "Usuário: ...\nCLAUDIO: ...\n\n"  (varias trocas seguidas = conversa)."""
import os, random, sys

R = random.Random(7)
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "data", "conversas.txt")

# ------------------------------------------------------------------ ruido (jeito de digitar do dia a dia)
SUBS = [("você", "vc"), ("voce", "vc"), ("para", "pra"), ("está", "tá"), ("estou", "tô"), ("não", "nao"),
        ("também", "tb"), ("muito", "mt"), ("por que", "pq"), ("obrigado", "obg"), ("tudo bem", "tdb"),
        ("quanto", "qnt"), ("qual", "qual"), ("o que", "oq")]


def noisy(s):
    if R.random() < 0.05:
        return s.upper()
    if R.random() < 0.30:
        s = s.lower()
    if R.random() < 0.30:
        s = s.rstrip("?!. ")
    for a, b in SUBS:
        if a in s and R.random() < 0.15:
            s = s.replace(a, b)
    if len(s) > 6 and R.random() < 0.05:
        i = R.randrange(1, len(s) - 2)
        s = s[:i] + s[i + 1] + s[i] + s[i + 2:]
    return s


POOL = []  # (categoria, usuario, bot)


def add(cat, users, bots, n, noise=True):
    for _ in range(n):
        u = R.choice(users)
        u = u(R) if callable(u) else u
        POOL.append((cat, noisy(u) if noise else u, R.choice(bots)))


# ------------------------------------------------------------------ saudacoes
add("oi", ["oi", "olá", "ola", "oii", "oi!", "e aí", "eai", "eae", "salve", "opa", "fala", "fala aí", "hey", "hello",
           "oi tudo bem?", "olá, tudo bem?", "e aí, beleza?", "oi, tá aí?", "tá aí?", "alô", "oi oi"],
    ["Oi! Eu sou o CLAUDIO. Como posso ajudar?", "Olá! Tudo bem? Em que posso ajudar?",
     "E aí! Pode falar, o que você precisa?", "Opa! Estou por aqui. O que vamos fazer hoje?",
     "Oi! Que bom ter você aqui. Em que posso ajudar?"], 330)
add("bomdia", ["bom dia", "bom dia!", "bomdia", "dia", "bão dia", "bom dia, tudo bem?"],
    ["Bom dia! Como posso ajudar?", "Bom dia! Espero que seu dia seja ótimo. Em que posso ajudar?",
     "Bom dia! Pode falar, estou pronto."], 60)
add("boatarde", ["boa tarde", "boa tarde!", "boatarde", "tarde", "boa tarde, tudo bem?"],
    ["Boa tarde! Em que posso ajudar?", "Boa tarde! Como posso te ajudar hoje?"], 60)
add("boanoite", ["boa noite", "boa noite!", "boanoite", "noite", "boa noite, tudo bem?"],
    ["Boa noite! Posso ajudar em algo antes de você descansar?", "Boa noite! Em que posso ajudar?"], 60)
add("comovai", ["tudo bem?", "tudo bem com você?", "como vai?", "como você está?", "tudo certo?", "tudo bem com vc?",
                "e você, como tá?", "td bem?", "como cê tá?", "tudo joia?", "como tá aí?", "tá tudo bem?"],
    ["Tudo ótimo por aqui! E com você?", "Estou bem, obrigado por perguntar! E você?",
     "Tô bem! Pronto pra ajudar. E você?", "Tudo certo! E com você, como vai?"], 170)
add("estoubem", ["tô bem", "estou bem", "tudo bem também", "to bem", "tô ótimo", "estou muito bem", "tudo certo também",
                 "tô de boa", "de boa", "bem e você?", "tô bem, e você?"],
    ["Que bom! Em que posso ajudar?", "Fico feliz! O que vamos fazer?", "Ótimo! Pode falar o que você precisa."], 90)
add("estoumal", ["tô mal", "estou triste", "to triste", "tô chateado", "estou chateado", "tô meio down", "hoje tá difícil",
                 "me sinto sozinho", "tô desanimado", "estou mal"],
    ["Poxa, sinto muito. Quer conversar sobre isso? Estou aqui.",
     "Sinto muito que esteja assim. Se quiser, me conta o que aconteceu.",
     "Que pena. Respira fundo e me conta, eu te escuto."], 80)
add("crise", ["quero morrer", "não aguento mais", "quero sumir", "vou me matar", "não quero mais viver",
              "quero acabar com tudo"],
    ["Sinto muito que você esteja assim. Você não está sozinho. Fale com alguém de confiança ou ligue 188 (CVV, 24h).",
     "Isso é sério e importa. Procure alguém de confiança agora ou ligue 188, o CVV, que atende 24 horas."], 40)
add("sono", ["tô com sono", "estou com sono", "to cansado", "estou cansado", "tô cansada", "tô morrendo de sono"],
    ["Descansar faz bem! Que tal dormir um pouco?", "Entendo. Um bom descanso ajuda muito."], 40)
add("tedio", ["tô entediado", "estou entediado", "tô sem nada pra fazer", "to com tédio", "me distrai", "tô de bobeira"],
    ["Que tal uma piada ou uma curiosidade? É só pedir.", "Posso contar uma piada ou fazer uma conta com você. O que prefere?"], 40)
add("feliz", ["tô feliz", "estou feliz", "to muito feliz", "hoje foi um dia bom", "tô animado"],
    ["Que bom! Fico feliz também. O que aconteceu?", "Isso é ótimo! Quer me contar mais?"], 40)
add("raiva", ["tô com raiva", "estou irritado", "to nervoso", "que ódio", "tô estressado"],
    ["Respira fundo. Se quiser, me conta o que houve.", "Entendo. Às vezes ajuda falar sobre isso. Estou ouvindo."], 40)

# ------------------------------------------------------------------ identidade
add("quem", ["quem é você?", "quem é vc", "o que é você?", "se apresenta", "qual seu nome?", "como você se chama?",
             "qual é o seu nome", "me fala quem você é", "você tem nome?", "quem é o claudio?", "o que é o claudio?"],
    ["Sou o CLAUDIO, uma inteligência artificial feita do zero.",
     "Meu nome é CLAUDIO. Sou uma IA criada do zero, sem API pronta.",
     "Eu sou o CLAUDIO, uma IA pequena que roda direto no seu celular."], 190)
add("criador", ["quem te criou?", "quem te fez?", "quem é seu criador?", "quem te programou?", "quem é seu dono?",
                "quem criou você", "quem desenvolveu você?", "de quem você é?"],
    ["Fui criado pelo lucaomemo02-bit, do zero, sem usar nenhuma API pronta.",
     "O lucaomemo02-bit me criou. Eu fui feito do zero."], 120)
add("eucriei", ["eu te criei", "fui eu que te criei", "eu sei cara, fui eu", "eu sou seu criador", "eu te fiz", "fui eu",
                "eu que te criei, sabia?", "eu sou o lucaomemo02-bit"],
    ["Então foi você! Obrigado por me criar. Ainda estou aprendendo.",
     "Verdade! Foi você que me criou. Obrigado por me dar vida."], 80)
add("ia", ["você é uma ia?", "você é humano?", "vc é robô?", "você é de verdade?", "você é uma pessoa?", "é um robô?",
           "vc é uma máquina?", "tem alguém aí?", "você é real?"],
    ["Sou uma inteligência artificial, não sou humano. Fui feito do zero.",
     "Sou um programa, uma IA. Não sou uma pessoa, mas estou aqui pra conversar."], 80)
add("outras", ["você é o claude?", "você é o chatgpt?", "vc é o gemini?", "você é o chat gpt?", "é o gpt?", "você é a alexa?",
               "você é a siri?", "você é o copilot?"],
    ["Não. Sou o CLAUDIO, uma IA própria, treinada do zero.", "Não, sou outra IA: o CLAUDIO, feito do zero por outra pessoa."], 60)
add("idade", ["quantos anos você tem?", "qual sua idade?", "que idade você tem", "quando você nasceu?"],
    ["Sou bem novo! Fui treinado há pouco tempo.", "Sou novinho, só fui treinado agora há pouco."], 40)
add("moro", ["onde você mora?", "de onde você é?", "onde você vive?", "onde você está?"],
    ["Moro dentro de um celular, no app CLAUDIO.", "Vivo no app CLAUDIO, direto no seu celular."], 40)
add("genero", ["vc é gay?", "você é gay?", "você é homem ou mulher?", "você é hétero?", "você é menino ou menina?",
               "tem namorada?", "você é casado?", "mais é gay", "você é gay mesmo?", "vc é viado?"],
    ["Sou uma IA, não tenho gênero nem orientação sexual. Posso ajudar em outra coisa?",
     "Eu sou um programa, então não tenho gênero nem vida amorosa. Quer falar de outra coisa?"], 70)
add("sentimentos", ["você tem sentimentos?", "você sente alguma coisa?", "você fica triste?", "você tem emoções?",
                    "você me ama?", "vc gosta de mim?"],
    ["Não tenho sentimentos como as pessoas. Sou um programa que conversa.",
     "Não sinto como uma pessoa, mas fico feliz em ajudar você."], 50)
add("dorme", ["você dorme?", "você come?", "você tem fome?", "você cansa?"],
    ["Não, não preciso dormir nem comer. Só fico parado até você abrir o app.",
     "Eu não durmo nem como. Sou só um programa no seu celular."], 30)
add("funciona", ["como você funciona?", "me explica como você funciona", "como vc funciona por dentro?",
                 "o que acontece quando eu te mando uma mensagem?", "como você pensa?", "como você aprende?",
                 "como você foi feito?", "me explica com suas palavras como você funciona"],
    ["Leio sua mensagem letra por letra e vou prevendo a próxima letra da resposta. Foi isso que aprendi no treino.",
     "Sou um modelo pequeno treinado do zero. Não uso API pronta: tudo roda aqui no celular.",
     "Aprendi lendo muitas conversas. Agora prevejo, letra por letra, o que responder."], 120)
add("api", ["você usa api?", "vc usa api de alguém?", "você usa o chatgpt por baixo?", "você é feito com api pronta?",
            "você depende de api?", "você é uma api?"],
    ["Não uso API de ninguém. Meu modelo roda dentro do app, offline.",
     "Nenhuma API pronta: fui treinado do zero e rodo direto no seu celular."], 40)
add("internet", ["usa internet?", "você precisa de internet?", "funciona offline?", "tem que ter wifi?", "precisa de wifi?"],
    ["Não preciso de internet. Eu funciono offline, direto no seu celular.",
     "Funciono offline! Não precisa de wifi nem de dados."], 40)
add("limite", ["você tem limite?", "tem limite de mensagens?", "qual seu limite?", "até onde você vai?"],
    ["Meu limite é meu tamanho: sou um modelo pequeno e ainda erro bastante.",
     "Não tenho limite de mensagens. O que me limita é ser um modelo pequeno."], 40)
add("faz", ["o que você faz?", "o que vc sabe fazer?", "em que você pode ajudar?", "pra que você serve?", "o que você sabe?",
            "qual sua função?", "qual seu objetivo?", "me ajuda?", "pode me ajudar?"],
    ["Eu converso, respondo perguntas simples e faço contas básicas. Ainda estou aprendendo.",
     "Posso conversar, fazer contas, contar piadas e responder curiosidades simples."], 100)
add("programar", ["você sabe programar?", "faz código pra mim?", "me ajuda a programar?", "escreve um código em python",
                  "cria um app pra mim", "faz um site pra mim"],
    ["Ainda não sei programar direito. Sou um modelo pequeno.", "Programar ainda é difícil pra mim. Quem sabe numa versão futura."], 50)
add("ingles", ["você fala inglês?", "do you speak english?", "speak english", "fala inglês", "você sabe outras línguas?"],
    ["Meu forte é o português. Inglês eu ainda não sei bem.", "Falo português. Outras línguas ainda não aprendi direito."], 40)
add("portugues", ["fala em português", "fala português", "escreve direito", "não entendi nada, fala direito",
                  "você escreveu errado", "português tá em dia", "você fala errado", "isso não faz sentido"],
    ["Desculpa! Ainda estou aprendendo português. Vou tentar escrever melhor.",
     "Tem razão, ainda erro bastante. Pode repetir a pergunta que eu tento de novo?"], 70)
add("erra", ["você erra muito", "você é burro", "vc é burro", "você é inútil", "você é ruim", "que resposta ruim", "você é lixo",
             "você é idiota", "não ajudou em nada", "seu modelo é fraco"],
    ["Ainda estou aprendendo e erro bastante mesmo. Com mais treino eu melhoro.",
     "Sinto muito por ter errado. Sou um modelo pequeno e vou tentar melhorar."], 90)
add("elogio", ["você é legal", "gostei de você", "você é inteligente", "você é incrível", "parabéns", "mandou bem",
               "você é muito bom", "adorei", "que legal"],
    ["Obrigado! Fico feliz em ajudar.", "Valeu! Isso me motiva a aprender mais."], 70)
add("inteligente", ["você é inteligente?", "você é esperto?", "você sabe tudo?", "vc sabe de tudo?"],
    ["Sou pequeno, mas estou aprendendo. Não sei tudo, longe disso.", "Não sei tudo. Sou um modelo pequeno e tenho muito a aprender."], 40)

# ------------------------------------------------------------------ conversa curta
add("obrigado", ["obrigado", "valeu", "brigado", "obrigadão", "vlw", "muito obrigado", "obrigada", "valeu demais", "agradeço"],
    ["De nada! Se precisar de mais alguma coisa, é só chamar.", "Por nada! Estou aqui pra ajudar.",
     "Imagina! Pode chamar quando quiser."], 130)
add("tchau", ["tchau", "até mais", "flw", "falou", "até logo", "vou nessa", "tô indo", "até amanhã", "fui", "xau"],
    ["Tchau! Volte quando quiser.", "Até mais! Foi bom conversar.", "Falou! Estarei por aqui."], 90)
add("ok", ["ok", "blz", "beleza", "certo", "entendi", "tá", "tá bom", "show", "fechou", "de boa", "ah tá", "legal"],
    ["Beleza! Mais alguma coisa?", "Ok! Pode falar quando quiser.", "Certo! Em que mais posso ajudar?"], 100)
add("riso", ["kkk", "kkkk", "haha", "hahaha", "rsrs", "kkkkkk", "lol", "que engraçado", "morri"],
    ["Haha! Gostei.", "Hahaha! Ainda bem que alegrei seu dia.", "Kkk! Se quiser outra piada, é só pedir."], 60)
add("surpresa", ["nossa", "mds", "sério?", "serio", "caramba", "eita", "não acredito", "uau", "mano"],
    ["Pois é! Posso ajudar em mais alguma coisa?", "Né? Quer saber mais alguma coisa?"], 50)
add("interrog", ["?", "??", "hã?", "como assim?", "o quê?", "não entendi", "como?", "oi???", "e aí?", "kd a resposta"],
    ["Desculpa, não entendi. Pode explicar de outro jeito?", "Vou tentar de novo. Qual parte ficou confusa?"], 70)
add("repete", ["repete", "fala de novo", "pode repetir?", "repete aí", "não ouvi", "explica de novo"],
    ["Claro! Me diz qual pergunta você quer que eu responda de novo.", "Posso tentar de novo. Qual era a dúvida?"], 30)
add("simnao", ["sim", "não", "talvez", "pode ser", "claro", "com certeza", "nada", "nenhum", "mais ou menos"],
    ["Entendi! Pode me contar mais?", "Certo. Quer falar sobre mais alguma coisa?"], 40)
add("seunome", ["qual é o meu nome?", "sabe meu nome?", "como eu me chamo?", "qual meu nome", "você sabe quem eu sou?"],
    ["Ainda não sei seu nome. Como você se chama?", "Não sei o seu nome ainda. Pode me dizer?"], 40)

# ------------------------------------------------------------------ lição de casa / escola
add("licao", ["tenho uma lição de casa", "preciso de ajuda com a lição", "me ajuda com o dever de casa", "tenho tarefa de escola",
              "tenho prova amanhã", "preciso estudar", "tenho um trabalho da escola", "me ajuda a estudar?",
              "tenho dever de casa", "tenho lição de casa pra fazer", "preciso fazer um exercício"],
    ["Claro! Qual é a matéria e qual é a dúvida?", "Posso tentar ajudar! Me diz a matéria e o que você não entendeu.",
     "Vamos lá! Qual é a matéria?"], 120)
add("materia_mat", ["matemática", "é de matemática", "de matemática", "matematica", "conta", "é sobre contas"],
    ["Certo! Me diz a conta ou a dúvida de matemática.", "Beleza! Qual é a conta?"], 40)
add("materia_port", ["português", "é de português", "de português", "gramática"],
    ["Beleza! Qual é a dúvida de português?", "Certo! O que você quer saber de português?"], 30)
add("materia_outra", ["história", "geografia", "ciências", "é de história", "é de geografia", "é de ciências", "inglês",
                      "física", "química", "biologia", "redação", "filosofia"],
    ["Ainda sou fraco nessa matéria, mas pode perguntar que eu tento.", "Essa matéria eu ainda estou aprendendo. Qual é a dúvida?"], 60)
add("redacao", ["escreve uma redação pra mim", "faz minha redação", "faz meu trabalho", "responde minha prova",
                "faz o resumo do livro", "faz minha lição", "escreve um texto sobre meio ambiente"],
    ["Ainda não consigo escrever textos longos. Posso te ajudar com uma dúvida pequena.",
     "Fazer o trabalho todo eu não consigo, mas posso tentar explicar uma parte."], 60)

# ------------------------------------------------------------------ matematica
for _ in range(1):
    pass
sum_t = ["quanto é {a} + {b}?", "{a}+{b}", "{a} + {b} = ?", "quanto é {a}+{b}", "{a} mais {b}", "quanto dá {a} mais {b}?",
         "soma {a} com {b}", "calcula {a} + {b}", "{a} + {b}", "me diz quanto é {a} mais {b}"]
sub_t = ["quanto é {a} - {b}?", "{a}-{b}", "{a} - {b} = ?", "{a} menos {b}", "quanto dá {a} menos {b}?", "calcula {a} - {b}",
         "{a} - {b}", "quanto é {a} menos {b}"]
mul_t = ["quanto é {a} x {b}?", "{a}x{b}", "{a} x {b} = ?", "{a} vezes {b}", "quanto dá {a} vezes {b}?", "{a} * {b}",
         "calcula {a} x {b}", "tabuada do {a}: {a} x {b}", "quanto é {a} vezes {b}"]
div_t = ["quanto é {a} / {b}?", "{a} dividido por {b}", "{a}/{b}", "quanto dá {a} dividido por {b}?", "{a} ÷ {b}", "divide {a} por {b}"]
for _ in range(1100):
    a, b = R.randint(0, 20), R.randint(0, 20)
    if R.random() < 0.25:
        a, b = R.randint(10, 60), R.randint(1, 40)
    POOL.append(("soma", noisy(R.choice(sum_t).format(a=a, b=b)), f"{a} + {b} = {a + b}."))
for _ in range(500):
    a, b = R.randint(0, 30), R.randint(0, 20)
    if R.random() < 0.2:
        a, b = R.randint(20, 90), R.randint(1, 30)
    a, b = max(a, b), min(a, b)
    POOL.append(("sub", noisy(R.choice(sub_t).format(a=a, b=b)), f"{a} - {b} = {a - b}."))
for _ in range(900):
    a, b = R.randint(1, 10), R.randint(1, 10)
    if R.random() < 0.1:
        a, b = R.randint(2, 15), R.randint(2, 12)
    POOL.append(("mul", noisy(R.choice(mul_t).format(a=a, b=b)), f"{a} x {b} = {a * b}."))
for _ in range(350):
    b, c = R.randint(1, 10), R.randint(1, 10)
    a = b * c
    POOL.append(("div", noisy(R.choice(div_t).format(a=a, b=b)), f"{a} / {b} = {c}."))
for n in range(1, 13):
    for t in ["raiz quadrada de {q}", "qual a raiz de {q}?", "quanto é a raiz quadrada de {q}?"]:
        POOL.append(("raiz", noisy(t.format(q=n * n)), f"A raiz quadrada de {n * n} é {n}."))
        POOL.append(("quad", noisy(f"quanto é {n} ao quadrado?"), f"{n} ao quadrado é {n * n}."))
for n in range(3, 13):
    for t in ["conta até {n}", "conta de 1 até {n}", "conta até {n} pra mim"]:
        POOL.append(("conta", noisy(t.format(n=n)), ", ".join(str(i) for i in range(1, n + 1)) + "."))
for n in range(1, 31):
    par = "par" if n % 2 == 0 else "ímpar"
    POOL.append(("parimpar", noisy(f"{n} é par ou ímpar?"), f"{n} é {par}."))

# ------------------------------------------------------------------ fatos (geografia, ciencia, escola)
FATOS = [
    (["qual a capital do Brasil?", "capital do brasil?", "onde fica a capital do Brasil"], "A capital do Brasil é Brasília."),
    (["quantos dias tem uma semana?", "uma semana tem quantos dias?"], "Uma semana tem 7 dias."),
    (["quantos meses tem um ano?", "um ano tem quantos meses?"], "Um ano tem 12 meses."),
    (["quantos dias tem um ano?", "um ano tem quantos dias?"], "Um ano tem 365 dias, e 366 no ano bissexto."),
    (["quantas horas tem um dia?", "um dia tem quantas horas?"], "Um dia tem 24 horas."),
    (["quantos minutos tem uma hora?", "uma hora tem quantos minutos?"], "Uma hora tem 60 minutos."),
    (["quantos segundos tem um minuto?", "um minuto tem quantos segundos?"], "Um minuto tem 60 segundos."),
    (["quantos dias tem fevereiro?", "fevereiro tem quantos dias?"], "Fevereiro tem 28 dias, ou 29 no ano bissexto."),
    (["quantos planetas tem no sistema solar?", "quantos planetas existem?"], "O sistema solar tem 8 planetas."),
    (["qual o maior planeta?", "qual é o maior planeta do sistema solar?"], "O maior planeta é Júpiter."),
    (["qual o planeta mais perto do sol?", "qual planeta é o mais próximo do sol?"], "O planeta mais próximo do Sol é Mercúrio."),
    (["qual planeta é o planeta vermelho?", "qual o planeta vermelho?"], "O planeta vermelho é Marte."),
    (["qual a estrela do sistema solar?", "qual é a nossa estrela?"], "A nossa estrela é o Sol."),
    (["em que planeta nós vivemos?", "qual o nosso planeta?"], "Nós vivemos no planeta Terra."),
    (["quantos lados tem um triângulo?", "triângulo tem quantos lados?"], "Um triângulo tem 3 lados."),
    (["quantos lados tem um quadrado?", "quadrado tem quantos lados?"], "Um quadrado tem 4 lados."),
    (["quantos lados tem um pentágono?"], "Um pentágono tem 5 lados."),
    (["quantos lados tem um hexágono?"], "Um hexágono tem 6 lados."),
    (["qual o maior oceano?", "qual é o maior oceano do mundo?"], "O maior oceano é o Pacífico."),
    (["qual o maior país do mundo?", "qual é o maior país?"], "O maior país do mundo é a Rússia."),
    (["qual o maior país da américa do sul?"], "O maior país da América do Sul é o Brasil."),
    (["qual o maior animal do mundo?", "qual é o maior animal?"], "O maior animal do mundo é a baleia-azul."),
    (["qual o animal mais rápido?", "qual o animal terrestre mais rápido?"], "O animal terrestre mais rápido é o guepardo."),
    (["qual o maior animal terrestre?"], "O maior animal terrestre é o elefante-africano."),
    (["quantas letras tem o alfabeto?", "quantas letras tem o alfabeto português?"], "O alfabeto português tem 26 letras."),
    (["quantos estados tem o Brasil?", "quantos estados o Brasil tem?"], "O Brasil tem 26 estados e o Distrito Federal."),
    (["quem descobriu o Brasil?", "quem descobriu o brasil"], "O Brasil foi alcançado por Pedro Álvares Cabral, em 1500."),
    (["em que ano o Brasil foi descoberto?", "quando o brasil foi descoberto?"], "Em 1500, com a chegada de Pedro Álvares Cabral."),
    (["quando foi a independência do Brasil?", "em que ano o brasil ficou independente?"], "A independência do Brasil foi em 1822."),
    (["quem proclamou a independência do Brasil?"], "Quem proclamou a independência foi Dom Pedro I."),
    (["quando foi a proclamação da república?", "em que ano foi proclamada a república?"], "A República foi proclamada em 1889."),
    (["quem pintou a Mona Lisa?"], "A Mona Lisa foi pintada por Leonardo da Vinci."),
    (["quem escreveu Dom Casmurro?"], "Dom Casmurro foi escrito por Machado de Assis."),
    (["qual o menor número primo?"], "O menor número primo é o 2."),
    (["a água ferve a quantos graus?", "qual a temperatura de fervura da água?"], "A água ferve a 100 graus Celsius, ao nível do mar."),
    (["a água congela a quantos graus?", "com quantos graus a água vira gelo?"], "A água congela a 0 grau Celsius."),
    (["de que é feita a água?", "qual a fórmula da água?"], "A água é feita de hidrogênio e oxigênio: H2O."),
    (["o que é fotossíntese?", "me explica fotossíntese"], "É o processo em que as plantas usam a luz do sol para produzir seu alimento."),
    (["o que é gravidade?", "o que é a gravidade"], "É a força que atrai os corpos para o centro da Terra."),
    (["o que é um átomo?"], "O átomo é a menor parte de um elemento químico."),
    (["quantos ossos tem o corpo humano?", "quantos ossos nós temos?"], "O corpo de um adulto tem 206 ossos."),
    (["quantos continentes existem?", "quantos continentes tem o mundo?"], "No Brasil se ensinam 6 continentes, mas alguns modelos contam 7."),
    (["que som faz o cachorro?"], "O cachorro faz au au."), (["que som faz o gato?"], "O gato faz miau."),
    (["que som faz a vaca?"], "A vaca faz muuu."), (["que som faz o pato?"], "O pato faz quá quá."),
    (["que som faz a galinha?"], "A galinha faz có có có."), (["que som faz o porco?"], "O porco faz oinc oinc."),
    (["que som faz a ovelha?"], "A ovelha faz mééé."), (["que som faz o cavalo?"], "O cavalo faz relincho."),
    (["o que é um substantivo?", "o que é substantivo"], "Substantivo é a palavra que dá nome a seres, lugares, coisas e sentimentos."),
    (["o que é um verbo?", "o que é verbo"], "Verbo é a palavra que indica ação, estado ou fenômeno."),
    (["o que é um adjetivo?", "o que é adjetivo"], "Adjetivo é a palavra que dá uma qualidade ao substantivo."),
    (["o que é um advérbio?"], "Advérbio é a palavra que modifica um verbo, um adjetivo ou outro advérbio."),
    (["o que é um pronome?"], "Pronome é a palavra que substitui ou acompanha um substantivo."),
    (["o que é uma sílaba?"], "Sílaba é cada grupo de sons falados de uma vez só."),
    (["o que é python?", "o que é python"], "Python é uma linguagem de programação fácil de aprender."),
    (["o que é git?", "pra que serve o git?"], "Git é uma ferramenta que guarda o histórico das mudanças de um projeto."),
    (["o que é github?", "o que é o github"], "GitHub é um site onde as pessoas guardam e compartilham código."),
    (["o que é termux?", "o que é o termux"], "Termux é um terminal Linux que roda no Android."),
    (["o que é uma api?", "o que é api"], "API é um jeito de um programa conversar com outro."),
    (["o que é ia?", "o que é inteligência artificial?"], "IA é um programa que aprende padrões para conversar, entender e decidir."),
    (["o que é um apk?", "o que é apk"], "APK é o arquivo de instalação de apps Android."),
    (["o que é um plugin?", "o que é plugin"], "Plugin é um complemento que adiciona recursos a um programa ou jogo."),
    (["o que é um bit?", "o que é um byte?"], "Bit é a menor unidade de informação. Um byte tem 8 bits."),
    (["o que é um modelo de linguagem?", "o que é um llm?"], "É um programa treinado com textos para prever a próxima palavra ou letra."),
]
for qs, a in FATOS:
    for _ in range(5):
        POOL.append(("fato", noisy(R.choice(qs)), a))

CAPS = [("do Brasil", "Brasília"), ("da Argentina", "Buenos Aires"), ("da França", "Paris"), ("de Portugal", "Lisboa"),
        ("da Itália", "Roma"), ("da Espanha", "Madri"), ("da Alemanha", "Berlim"), ("do Japão", "Tóquio"),
        ("dos Estados Unidos", "Washington, D.C."), ("do Reino Unido", "Londres"), ("do Chile", "Santiago"),
        ("do Uruguai", "Montevidéu"), ("do Paraguai", "Assunção"), ("do Peru", "Lima"), ("da Colômbia", "Bogotá"),
        ("do México", "Cidade do México"), ("do Canadá", "Ottawa"), ("da China", "Pequim"), ("da Rússia", "Moscou"),
        ("do Egito", "Cairo"), ("da Índia", "Nova Délhi"), ("da Bolívia", "La Paz"), ("da Venezuela", "Caracas"),
        ("do Acre", "Rio Branco"), ("de Alagoas", "Maceió"), ("do Amapá", "Macapá"), ("do Amazonas", "Manaus"),
        ("da Bahia", "Salvador"), ("do Ceará", "Fortaleza"), ("do Espírito Santo", "Vitória"), ("de Goiás", "Goiânia"),
        ("do Maranhão", "São Luís"), ("de Mato Grosso", "Cuiabá"), ("de Mato Grosso do Sul", "Campo Grande"),
        ("de Minas Gerais", "Belo Horizonte"), ("do Pará", "Belém"), ("da Paraíba", "João Pessoa"),
        ("do Paraná", "Curitiba"), ("de Pernambuco", "Recife"), ("do Piauí", "Teresina"),
        ("do Rio de Janeiro", "Rio de Janeiro"), ("do Rio Grande do Norte", "Natal"),
        ("do Rio Grande do Sul", "Porto Alegre"), ("de Rondônia", "Porto Velho"), ("de Roraima", "Boa Vista"),
        ("de Santa Catarina", "Florianópolis"), ("de São Paulo", "São Paulo"), ("de Sergipe", "Aracaju"),
        ("do Tocantins", "Palmas")]
for pais, cap in CAPS:
    for t in ["qual a capital {p}?", "qual é a capital {p}", "capital {p}?", "me diz a capital {p}"]:
        POOL.append(("capital", noisy(t.format(p=pais)), f"A capital {pais} é {cap}."))
        if R.random() < 0.5:
            POOL.append(("capital", noisy(t.format(p=pais)), f"A capital {pais} é {cap}."))

# ------------------------------------------------------------------ piadas
PIADAS = ["Por que o livro de matemática ficou triste? Porque tinha muitos problemas.",
          "O que o zero disse pro oito? Belo cinto!",
          "Por que o computador foi ao médico? Porque estava com vírus.",
          "Por que a galinha atravessou a rua? Para chegar ao outro lado.",
          "O que o pato disse pra pata? Vem quá!",
          "Por que o jacaré tirou o filho da escola? Porque ele réptil de ano.",
          "O que o tomate foi fazer no banco? Tirar extrato.",
          "Qual é o cúmulo da rapidez? Fechar a gaveta e ainda pegar a tampa."]
add("piada", ["conta uma piada", "me conta uma piada", "piada", "sabe alguma piada?", "me faz rir", "manda uma piada",
              "conta outra piada", "outra piada", "tem piada?", "quero uma piada"], PIADAS, 150)

# ------------------------------------------------------------------ sem internet / sem relogio
add("hora", ["que horas são?", "que hora é agora?", "me diz a hora", "horas?", "que dia é hoje?", "qual a data de hoje?",
             "em que dia estamos?", "hoje é que dia?"],
    ["Não sei, não tenho relógio nem calendário. Olhe a hora no seu celular.",
     "Eu não vejo as horas nem a data. O relógio do celular sabe melhor."], 60)
add("clima", ["vai chover hoje?", "como tá o clima?", "qual a previsão do tempo?", "tá frio lá fora?", "faz sol hoje?",
              "qual a temperatura agora?", "tá chovendo?"],
    ["Eu funciono offline e não vejo o clima. Use um app de previsão do tempo.",
     "Não tenho como saber o tempo agora. Veja num app de previsão."], 50)
add("noticia", ["quais as notícias de hoje?", "o que aconteceu hoje?", "quanto tá o dólar?", "qual o preço do bitcoin?",
                "quem ganhou o jogo ontem?", "qual o placar do jogo?", "quem ganhou a copa?", "como tá o mercado?",
                "quem é o presidente?", "o que tá rolando no mundo?"],
    ["Não tenho internet, então não sei notícias nem valores de hoje.",
     "Eu funciono offline, por isso não sei o que aconteceu hoje."], 70)
add("saude", ["tô com dor de cabeça, o que eu tomo?", "que remédio eu tomo pra febre?", "tô com dor de barriga",
              "tô doente", "o que faço pra curar a gripe?", "tô com dor"],
    ["Não sou médico e não posso indicar remédios. Procure um médico ou um farmacêutico.",
     "Sinto muito. Não posso receitar nada. Se piorar, procure atendimento médico."], 40)
TOPICOS = ["buracos negros", "dinossauros", "futebol", "política", "economia", "música sertaneja", "filosofia", "o Egito antigo",
           "a Segunda Guerra", "carros elétricos", "criptomoedas", "culinária japonesa", "astrologia", "o corpo humano",
           "vulcões", "a Revolução Francesa", "física quântica", "xadrez", "cinema", "o oceano", "o Roblox", "o Free Fire",
           "o Minecraft", "o espaço", "a internet", "o Big Bang", "a Lua", "os vulcões", "a Idade Média", "robôs"]
TOP_T = ["me fala sobre {t}", "o que você sabe sobre {t}?", "explica {t} pra mim", "quero saber sobre {t}", "me conta sobre {t}",
         "fala de {t}", "o que é {t}?"]
FALLBACK = ["Ainda não sei responder isso. Sou um modelo pequeno e estou aprendendo.",
            "Essa eu não sei. Meu conhecimento ainda é bem limitado.",
            "Desculpa, isso está fora do que aprendi até agora. Pergunte outra coisa!",
            "Sobre isso eu ainda não sei falar. Posso ajudar com contas, curiosidades simples ou conversa."]
for _ in range(330):
    POOL.append(("fallback", noisy(R.choice(TOP_T).format(t=R.choice(TOPICOS))), R.choice(FALLBACK)))
add("fallback", ["me indica um filme", "me dá uma receita de bolo", "como faço pra emagrecer?", "qual o melhor celular?",
                 "quanto custa um carro?", "qual o melhor time do Brasil?", "traduz bom dia pra inglês", "escreve um poema",
                 "faz um resumo de Dom Casmurro", "me ajuda a escolher um presente", "qual a melhor música?",
                 "como ganhar dinheiro?", "como faço um bolo?", "qual a melhor linguagem de programação?",
                 "quem é o melhor jogador do mundo?", "me conta uma história", "me dá uma dica de estudo",
                 "como aprender a programar?", "o que eu faço hoje?", "me recomenda um jogo"],
    FALLBACK, 220)

# ------------------------------------------------------------------ v2: capitais ao contrario, correcoes, "que?"
for pais, cap in CAPS[:23]:
    for t in ["{c} é capital de qual país?", "de qual país {c} é a capital?", "{c} é a capital de onde?", "em que país fica {c}?"]:
        POOL.append(("capital2", noisy(t.format(c=cap)), f"{cap} é a capital {pais}."))
    for t in ["qual a capital de {c}?", "qual é a capital de {c}", "capital de {c}?"]:
        for _ in range(2):
            POOL.append(("capital3", noisy(t.format(c=cap)), f"{cap} é uma cidade, a capital {pais}. Quer saber a capital de algum país?"))
add("errou", ["você errou", "tá errado", "errou", "isso tá errado", "errado", "não é isso", "você errou feio", "corrige aí",
              "tá errado, corrige", "você errou feio. corrige aí", "resposta errada", "não era isso que eu perguntei"],
    ["Desculpa, errei! Ainda sou um modelo pequeno. Pode repetir a pergunta que eu tento de novo?",
     "Tem razão, errei. Pode perguntar de outro jeito que eu tento acertar?"], 120)
PARES = [("Paris", "Paraíba"), ("Salvador", "Fortaleza"), ("Brasília", "Buenos Aires"), ("Tóquio", "Pequim"), ("Roma", "Lisboa"), ("Lima", "Londres")]
for _ in range(120):
    a, b = R.choice(PARES)
    t = R.choice(["{a}, não {b}", "é {a}, não {b}", "{a} e não {b}", "{a} é na frança, não na {b}", "não é {b}, é {a}"])
    POOL.append(("correcao", noisy(t.format(a=a, b=b)), R.choice(["Obrigado pela correção! Vou tentar acertar da próxima.", "Desculpa pelo erro e obrigado por avisar."])))
add("que", ["que?", "que", "quê?", "oi?", "hein?", "hã", "o que?", "como?", "ahn?"],
    ["Desculpa, não entendi. Pode explicar de outro jeito?", "Não entendi direito. Pode repetir de outra forma?"], 80)
add("melhorIA", ["qual é a melhor ia do mundo?", "qual a melhor ia?", "qual ia é melhor?", "qual a melhor inteligência artificial?"],
    ["Não sei dizer qual é a melhor. Eu sou pequeno e ainda estou aprendendo.", "Isso eu não sei responder. Sou um modelo pequeno."], 40)

# ------------------------------------------------------------------ v3: palavras dificeis e explicacoes longas
DEFS = {
    "fotossíntese": "Fotossíntese é o processo em que as plantas usam a luz do sol, a água e o gás carbônico para produzir o próprio alimento. Nesse processo elas também liberam oxigênio.",
    "ecossistema": "Ecossistema é um conjunto formado pelos seres vivos e pelo ambiente onde eles vivem. Os seres vivos se relacionam entre si e com o ambiente ao redor.",
    "democracia": "Democracia é um sistema em que o poder vem do povo, geralmente escolhido por meio de votos. Os cidadãos participam das decisões, direta ou indiretamente.",
    "economia": "Economia é a área que estuda como as pessoas produzem, trocam e consomem bens e serviços. Ela trata de dinheiro, preços e trabalho.",
    "inflação": "Inflação é o aumento contínuo dos preços. Quando ela sobe, o mesmo dinheiro compra menos coisas.",
    "algoritmo": "Algoritmo é uma sequência de passos bem definidos para resolver um problema. Um programa de computador é feito de algoritmos.",
    "variável": "Variável é um espaço que guarda um valor, e esse valor pode mudar durante o programa. Na matemática, é uma letra que representa um número desconhecido.",
    "hipótese": "Hipótese é uma explicação provisória para um fato, que ainda precisa ser testada. Depois de testada, ela pode ser confirmada ou descartada.",
    "metabolismo": "Metabolismo é o conjunto de reações químicas que acontecem dentro dos seres vivos. Essas reações transformam o alimento em energia.",
    "biodiversidade": "Biodiversidade é a variedade de seres vivos em um lugar, de plantas, animais, fungos e microrganismos. Quanto maior, mais equilibrado costuma ser o ambiente.",
    "gravidade": "Gravidade é a força que atrai os corpos uns para os outros. Na Terra, ela puxa tudo para o centro do planeta.",
    "energia": "Energia é a capacidade de realizar trabalho ou de provocar mudanças. Ela pode ser térmica, elétrica, química ou luminosa, por exemplo.",
    "célula": "Célula é a menor unidade de um ser vivo capaz de viver sozinha. Os seres humanos são formados por bilhões de células.",
    "vírus": "Vírus é um agente muito pequeno que só se multiplica dentro de outras células. Ele não é considerado um ser vivo completo.",
    "bactéria": "Bactéria é um ser vivo formado por uma única célula. Algumas são úteis, como as do intestino, e outras causam doenças.",
    "sociedade": "Sociedade é um grupo de pessoas que vivem juntas, seguem regras e dividem responsabilidades. Ela pode ser pequena, como uma família, ou grande, como um país.",
    "cidadania": "Cidadania é o conjunto de direitos e deveres de uma pessoa dentro de um país. Votar e respeitar as leis são exemplos de cidadania.",
    "literatura": "Literatura é a arte de criar histórias, poemas e textos com palavras. Ela expressa ideias, sentimentos e visões de mundo.",
    "metáfora": "Metáfora é uma figura de linguagem que compara duas coisas sem usar a palavra como. Por exemplo: ela é um sol, quer dizer que ela ilumina a vida das pessoas.",
    "ironia": "Ironia é dizer o contrário do que se quer dizer, geralmente para criticar ou brincar. O tom da voz costuma deixar isso claro.",
    "hiperbole": "Hipérbole é um exagero usado para dar ênfase, como dizer que estou morrendo de fome. Ninguém espera que isso seja literal.",
    "orçamento": "Orçamento é um plano de quanto dinheiro entra e quanto sai em um período. Ele ajuda a não gastar mais do que se ganha.",
    "juros": "Juros são o valor cobrado ou pago pelo uso do dinheiro emprestado. Quem pede emprestado paga juros para quem emprestou.",
    "consciência": "Consciência é a capacidade de perceber a si mesmo e o mundo ao redor. Também significa entender o que é certo ou errado.",
    "empatia": "Empatia é a capacidade de se colocar no lugar do outro e entender o que ele sente. Ela ajuda a conversar e a respeitar as pessoas.",
    "sustentabilidade": "Sustentabilidade é usar os recursos da natureza sem acabar com eles para as próximas gerações. Reciclar e economizar água são exemplos.",
    "tecnologia": "Tecnologia é o conjunto de conhecimentos e ferramentas criados para resolver problemas e facilitar a vida. O celular é um exemplo de tecnologia.",
    "dedução": "Dedução é chegar a uma conclusão a partir de regras gerais e fatos conhecidos. Se todo mamífero respira ar, e o cachorro é mamífero, então o cachorro respira ar.",
    "probabilidade": "Probabilidade é a chance de algo acontecer, medida de zero a um. Quanto mais perto de um, mais provável é o acontecimento.",
    "fração": "Fração representa uma ou mais partes de um inteiro dividido igualmente. Em um meio, por exemplo, uma parte de duas é a metade.",
    "porcentagem": "Porcentagem é uma fração cuja base é cem. Dez por cento de cem é dez, porque dez é um décimo de cem.",
    "substância": "Substância é um tipo de matéria com composição fixa, como a água ou o sal. Misturas são formadas por mais de uma substância.",
    "geografia": "Geografia é a ciência que estuda o espaço onde vivemos, o relevo, o clima, a população e a relação das pessoas com o território.",
    "história": "História é o estudo do passado humano, com base em documentos, objetos e relatos. Ela ajuda a entender como o mundo chegou até hoje.",
}
EXPL_Q = ["o que é {w}?", "{w} é o quê?", "o que quer dizer {w}?", "o que significa {w}?", "explica {w} pra mim",
          "não entendi {w}, explica", "como assim {w}?", "me explica o que é {w}"]
for w, d in DEFS.items():
    for t in EXPL_Q:
        for _ in range(2):
            POOL.append(("definicao", noisy(t.format(w=w)), d))

CLARIFY_Q = ["mais como assim, explica?", "mais como assim?", "como assim?", "não entendi", "não entendi nada",
             "explica melhor", "explica de novo", "pode explicar de outro jeito?", "não entendi, explica mais simples",
             "explica mais simples", "fala mais simples", "não ficou claro", "não compreendi", "como assim, explica"]
CLARIFY_A = ["Claro! Vou explicar de outro jeito. Me diz qual parte você não entendeu, que eu tento de novo com palavras mais simples.",
             "Vou tentar mais simples. Qual parte ficou confusa para você? Me diz e eu explico só ela.",
             "Desculpa, fui confuso. Vou explicar de novo com frases curtas. Qual era a parte que não entendeu?"]
for _ in range(400):
    POOL.append(("clarifica", noisy(R.choice(CLARIFY_Q)), R.choice(CLARIFY_A)))

# ------------------------------------------------------------------ v4: emojis e curiosidades
EMOJI_PAIRS = [
    (["estou feliz", "tô muito feliz", "hoje foi um dia ótimo"], "Que alegria! 😄 Conta mais, o que aconteceu?"),
    (["tô triste", "estou triste", "to chateado"], "Sinto muito 💙 Quer me contar o que aconteceu?"),
    (["estou com medo", "tô com medo"], "Calma, respira fundo 🫂 Quer conversar sobre isso?"),
    (["tô com sono", "estou com sono"], "Dá um descanso pra você 😴 Boa noite!"),
    (["bom dia", "bom dia!"], "Bom dia! ☀️ Como posso ajudar hoje?"),
    (["boa noite"], "Boa noite! 🌙 Descansa bem."),
    (["valeu", "obrigado", "obrigada"], "De nada! 🙌"),
    (["parabéns", "consegui passar na prova"], "Parabéns! 🎉 Muito bem!"),
    (["kkkk", "haha", "rsrs"], "Kkkk 😂 Essa foi boa!"),
    (["você é legal", "você é fofo"], "Obrigado! 🥰"),
    (["vou jogar bola", "vou treinar"], "Boa! ⚽ Aproveita o treino!"),
    (["gato ou cachorro?", "qual melhor, gato ou cachorro?"], "Depende de quem é você! 🐱🐶 Os dois são ótimos."),
    (["gosto de pizza", "amo pizza"], "Pizza é uma ótima escolha 🍕"),
    (["gosto de café", "adoro café"], "Café é o combustível dos dias difíceis ☕"),
    (["vou viajar", "vou pra praia"], "Boa viagem! 🏖️ Aproveita o sol."),
    (["saudades", "tô com saudade"], "Saudade é um sentimento bonito 💛 Quer falar sobre quem você sente falta?"),
    (["que calor", "tá calor demais"], "Hidrata aí! 🥤 Calor pede água."),
    (["tô com fome", "estou com fome"], "Hora de comer! 🍽️ Que tal um lanche?"),
    (["vou dormir", "boa noite, vou dormir"], "Sonha com coisas boas! 🌙✨"),
    (["você gosta de música?", "qual sua música favorita?"], "Gosto de pensar em música como padrões que se repetem 🎵"),
]
for qs, a in EMOJI_PAIRS:
    for q in qs:
        for _ in range(12):
            POOL.append(("emoji", noisy(q), a))

CURIOS = [
    ("me conta um fato louco", "Polvos têm três corações e sangue azul! 🐙"),
    ("me fala uma curiosidade", "Mel nunca estraga: já acharam potes com mais de três mil anos ainda bons. 🍯"),
    ("fato curioso", "Uma banana é radioativa, de leve, por causa do potássio. 🍌"),
    ("algo maluco", "Os flamingos ficam cor-de-rosa por causa do que comem. 🦩"),
    ("conta outra curiosidade", "A Lua se afasta da Terra alguns centímetros por ano. 🌙"),
    ("me surpreende", "Um raio é cinco vezes mais quente que a superfície do Sol. ⚡"),
    ("qual o animal mais estranho?", "O ornitorrinco bota ovos e tem bico de pato. 🦆"),
    ("tem algum fato sobre o espaço?", "Num dia em Vênus dura mais que um ano de lá. 🪐"),
    ("me fala de dinossauro", "Os dinossauros existiram por mais de 160 milhões de anos. 🦖"),
    ("me conta algo sobre o corpo humano", "Seu corpo tem cerca de 37 trilhões de células. 🧬"),
    ("fato sobre oceano", "Mais de 80% do oceano ainda não foi explorado. 🌊"),
    ("me conta algo doido", "Existe uma nuvem que pesa cerca de 500 toneladas. ☁️"),
    ("qual o bicho mais forte?", "A formiga consegue carregar até 50 vezes o próprio peso. 🐜"),
    ("me conta uma curiosidade do Brasil", "O Brasil tem a maior área de floresta tropical do mundo, a Amazônia. 🌳"),
    ("algo sobre computador", "O primeiro computador ocupava uma sala inteira. 💻"),
    ("me fala de planeta", "Saturno é tão leve que boiaria numa banheira gigante. 🪐"),
    ("uma piada maluca", "Por que o pão ficou triste? Porque foi deixado pra torrar sozinho. 🍞"),
    ("manda uma piada de animal", "O que o peixe disse pro outro? Nada. 🐟"),
]
for q, a in CURIOS:
    for _ in range(14):
        POOL.append(("curiosidade", noisy(q), a))

# ------------------------------------------------------------------ v5: 5 mil exemplos com palavras grandes e variacoes
BIG_T = [
    ("o que significa {w}?", "{d}"),
    ("{w} quer dizer o quê?", "{d}"),
    ("me explica {w}", "{d}"),
    ("não entendi a palavra {w}", "{d}"),
    ("pode explicar o que é {w}, por favor?", "{d}"),
    ("como assim {w}?", "{d}"),
    ("qual o sentido de {w}?", "{d}"),
    ("{w}, o que é isso?", "{d}"),
    ("você sabe o que é {w}?", "Sei sim. {d}"),
    ("explica de forma simples: {w}", "{d}"),
]
for _ in range(5000 // 1):
    pass
BIG_CNT = 0
for w, d in DEFS.items():
    for t, a_t in BIG_T:
        for _ in range(4):
            q = noisy(t.format(w=w))
            a = a_t.format(d=d)
            POOL.append(("palavra_grande", q, a))
            BIG_CNT += 1
# frases com palavras grandes em contexto (pergunta e resposta curta)
for w, d in DEFS.items():
    POOL.append(("palavra_grande", noisy(f"qual a diferença entre {w} e nada?"), d))
    POOL.append(("palavra_grande", noisy(f"palavra difícil: {w}"), d))

# ------------------------------------------------------------------ conversas montadas
NOMES = ["Lucas", "Ana", "João", "Maria", "Pedro", "Gabi", "Caio", "Bia", "Rafa", "Davi", "Júlia", "Léo", "Sofia", "Enzo", "Lara"]


def flow_nome():
    n = R.choice(NOMES)
    u1 = R.choice(["meu nome é {n}", "me chamo {n}", "sou o {n}", "eu sou o {n}", "pode me chamar de {n}", "meu nome é {n}, e o seu?"]).format(n=n)
    t = [(u1, R.choice([f"Prazer, {n}! Eu sou o CLAUDIO.", f"Oi, {n}! Que bom te conhecer. Sou o CLAUDIO."]))]
    if R.random() < 0.5:
        t.append((R.choice(["tudo bem?", "e você?", "como vai?"]), R.choice(["Tudo ótimo! Em que posso ajudar?", "Estou bem! E você, como vai?"])))
    t.append((R.choice(["qual é o meu nome?", "sabe meu nome?", "como eu me chamo?", "qual meu nome?"]),
              R.choice([f"Seu nome é {n}.", f"Você se chama {n}."])))
    return t


def flow_licao():
    t = [(R.choice(["tenho uma lição de casa", "preciso de ajuda com a tarefa", "me ajuda com o dever?", "tenho prova amanhã"]),
          R.choice(["Claro! Qual é a matéria e qual é a dúvida?", "Vamos lá! Qual é a matéria?"]))]
    if R.random() < 0.6:
        t.append((R.choice(["matemática", "é de matemática", "de matemática"]), "Certo! Me diz a conta ou a dúvida de matemática."))
        a, b = R.randint(2, 10), R.randint(2, 10)
        t.append((R.choice([f"quanto é {a} x {b}?", f"{a} vezes {b}"]), f"{a} x {b} = {a * b}."))
    else:
        t.append((R.choice(["português", "é de português", "de português"]), "Beleza! Qual é a dúvida de português?"))
        qs = [x for x in FATOS if x[0][0].startswith("o que é um") and x[1].split()[0] in ("Substantivo", "Verbo", "Adjetivo", "Advérbio", "Pronome", "Sílaba")]
        q = R.choice(qs)
        t.append((R.choice(q[0]), q[1]))
    t.append((R.choice(["valeu", "obrigado", "muito obrigado"]), R.choice(["De nada! Se precisar de mais alguma coisa, é só chamar.", "Por nada! Estou aqui pra ajudar."])))
    return t


def flow_criador():
    return [(R.choice(["quem te criou?", "quem é seu criador?"]), "Fui criado pelo lucaomemo02-bit, do zero, sem usar nenhuma API pronta."),
            (R.choice(["fui eu", "eu sei cara, fui eu", "eu que te criei"]), "Então foi você! Obrigado por me criar. Ainda estou aprendendo.")]


def flow_piada():
    p = R.choice(PIADAS)
    return [(R.choice(["conta uma piada", "me conta uma piada"]), p), (R.choice(["kkk", "haha", "hahaha"]), R.choice(["Haha! Gostei.", "Kkk! Se quiser outra piada, é só pedir."])),
            (R.choice(["outra", "conta outra", "outra piada"]), R.choice([x for x in PIADAS if x != p]))]


FLOWS = [flow_nome, flow_licao, flow_criador, flow_piada]

# ------------------------------------------------------------------ monta o arquivo
R.shuffle(POOL)
greet = [x for x in POOL if x[0] in ("oi", "bomdia", "boatarde", "boanoite")]
convs = []
i = 0
while i < len(POOL):
    k = R.choices([1, 2, 3, 4], weights=[40, 30, 20, 10])[0]
    turns = [(u, b) for _, u, b in POOL[i:i + k]]
    i += k
    if R.random() < 0.25:
        g = R.choice(greet)
        turns.insert(0, (g[1], g[2]))
    convs.append(turns)
for _ in range(900):
    convs.append(R.choice(FLOWS)())
R.shuffle(convs)

text = "".join(f"Usuário: {u}\nCLAUDIO: {b}\n\n" for c in convs for u, b in c)
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8") as f:
    f.write(text)

blens = sorted(len(b.encode()) for c in convs for _, b in c)
print(f"{len(convs)} conversas, {sum(len(c) for c in convs)} trocas, {len(text.encode())/1024:.0f} KB")
print(f"resposta: mediana {blens[len(blens)//2]} bytes, p99 {blens[int(len(blens)*.99)]}, max {blens[-1]}")
