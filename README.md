# DMZ: Better Visual Forms

Addon do **DragonMine Z 2.2** (Forge 1.20.1) que junta os antigos **DMZ SSJ4 Armors** e **DMZ Form Options** e acrescenta atalhos e opções visuais.
Precisa do addon no cliente (e no servidor, se jogar em servidor, para as opções dos JSON das formas sincronizarem).

> Não foi compilado nem testado dentro do jogo. Se algo não funcionar, veja `logs/latest.log` e procure por `dmz_better_visual_forms`.

## Como compilar pelo GitHub

Suba esta pasta para um repositório novo. A aba **Actions** compila sozinha; o `.jar` fica em **Artifacts → dmz-better-visual-forms**.
Se for migrar, **remova** os jars antigos `dmz_ssj4_armors` e `dmz_form_options` da pasta `mods`.

## Atalhos (mudam em Controles → DMZ: Better Visual Forms)

| Tecla | O que faz |
|---|---|
| **F6** | Liga/desliga **Minha Aura - Estilo 3D** |
| **F7** | Liga/desliga **Contornos de Transformação** |
| **F8** | **Solta/amarra a cauda** (mesmo caminho do menu radial do DMZ). Não faz nada enquanto a forma atual força a cauda (`forceLooseTail` / `forceTiedTail`) |

F9 está livre.

### Voltar direto à forma base

- Tecla **Voltar à Forma Base** (*Return to Base Form*) em Controles → DMZ: Better Visual Forms. Vem sem tecla (indefinida); escolha a sua (ex.: Alt+H ou Alt+G).

## Menu Visuais do DMZ (Configurações)

- **Estado de Aura ao Transformar**: *Desativado* (usa o do próprio jogo), *Temporário* (aura por ~10 s depois de transformar; `auraStateSeconds` no toml) ou *Sempre Ativo* (Estado de Aura ligado enquanto você está transformado). É só visual, no seu cliente.
- **Raios das Transformações**: *Desativado* (sem raios de forma), *Reduzido* (raios só ~5 s depois de transformar, ao usar a aura de ki, ou com o Estado de Aura ligado; `raysSeconds` no toml) ou *Sempre Ativo* (igual ao DMZ). Os raios do surto/reserva de ki não mudam.

Também ficam em `config/dmz_better_visual_forms-client.toml`.

## Roupas por forma (antigo SSJ4 Armors)

A roupa troca quando você está em **SSJ4 do GT** (pasta `ssj4gt`) ou **SSJ4 do Daima** (pasta `ssj4d`), detectados sozinhos pelo modelo da forma.
A transição **acompanha a transformação**: na lenta (segurando G) a roupa muda junto com a carga; na instantânea, o DMZ faz uma transição curta e ela segue.
A cauda também: se a forma de destino força a cauda, ela solta/amarra quando a transformação passa da metade.

Texturas (no addon ou em qualquer resource pack, namespace `dmz_ssj4_armors`, o mesmo de antes):

```
assets/dmz_ssj4_armors/textures/armor/ssj4gt/<nome da textura>.png
assets/dmz_ssj4_armors/textures/armor/ssj4d/<nome da textura>.png
```

Só precisa incluir as peças que mudam; peça que não existe na pasta usa a roupa original do DMZ. F3 + T recarrega.

Outras formas: `config/dmz_better_visual_forms-forms.json` (o arquivo do antigo `dmz_ssj4_armors-forms.json` é copiado na primeira vez):

```json
{
  "race.dragonminez.saiyan.form.supersaiyan.supersaiyan3": "ssj3",
  "race.dragonminez.saiyan.form.supersaiyan.supersaiyanmastered": "ssjdominado"
}
```

**Stack forms (Kaio-ken etc.)**: `stack.<grupo>.<forma>` (ou `stack.<grupo>.*` para o grupo todo). Forma + stack: junte com `+`.
Prioridade: combinação > forma > stack.

```json
{
  "stack.kaioken.x10": "kaioken",
  "race.dragonminez.saiyan.form.supersaiyan.supersaiyan4+stack.kaioken.x10": "ssj4kaioken",
  "race.dragonminez.saiyan.form.supersaiyanblue.supersaiyanblue+stack.kaioken.*": "bluekaioken"
}
```

**Mangas**: nas formas "buffed" (ex.: SSJ Full Power) a roupa original do DMZ é mantida, com manga e munhequeira. Só o SSJ4 (GT e Daima) tira a manga junto com a transformação quando a pasta da forma não tem manga (`fadeSleeves` no toml).
A camisa e as mangas somem de cima para baixo (na transformação lenta e na instantânea). No SSJ4 GT e no SSJ4 Daima, cada pixel que some solta uma partícula na posição dele no corpo e com a cor dele (às vezes juntas em formas de 2 ou 3 pixels, "I" e "L"); ela sai de leve para fora do corpo e cai balançando e girando, como folha, até o chão (`dissolveParticles` liga/desliga e `dissolveParticleCount` limita a quantidade, no toml).

`true` = automático (pasta `ssj4d` ou `ssj4gt` pelo modelo; formas sem modelo SSJ4 ficam como estão), `false` = não troca, `"nome"` = usa a pasta `armor/nome/`. O arquivo é relido quando salva.

## Opções

| Opção | Tipo / padrão | O que faz |
|---|---|---|
| `forceTiedTail` | boolean / `false` | A cauda fica amarrada na cintura nessa forma (útil no SSJ3, em que a cauda some dentro do cabelo). |
| `forceLooseTail` | boolean / `false` | A cauda fica solta nessa forma (útil no SSJ4). Se as duas estiverem `true`, a solta vence. |
| `stackTintAffectsHairAndTail` | boolean / `true` | Vale na forma **base** (ex.: Blue). Com `false`, a tinta de uma forma empilhável (Kaio-ken) **não** pinta cabelo e cauda. |
| `stackTintHairAndTailIntensity` | número / `-1` | Vale na forma **base**. De 0 a 1: intensidade da tinta da forma empilhável **no cabelo, na cauda e nas sobrancelhas**. `-1` = usa a intensidade da própria forma empilhável. |
| `stackTintColor` | texto / `""` | Vale na forma **base**. Cor da tinta da forma empilhável **na pele** (corpo). `""` ou `"#"` = usa a cor da própria forma empilhável. |
| `stackTintIntensity` | número / `-1` | Vale na forma **base**. De 0 a 1: intensidade da tinta da forma empilhável **na pele**. `-1` = usa a intensidade da própria forma empilhável; `0` = sem tinta na pele. |
| `stackOutlinePrimaryColor` | texto / `""` | Vale na forma **base**. Cor **primária** do outline enquanto uma forma empilhável está ativa. `""` ou `"#"` = usa a cor primária do outline da própria forma empilhável. |
| `stackOutlineThicknessMultiplicator` | número / `1.0` | Vale na forma **base**. Multiplica a espessura do outline **da forma empilhável** (cada nível com a sua). `2.0` = o dobro, `1.0` = igual. |
| `stackOutlineColorMode` | texto / `""` | Vale na forma **base**. `"pulse"` ou `"gradient"` para o outline da forma empilhável. `""` = usa o modo do próprio outline da empilhável. |
| `scleraColor` | texto / `""` | Cor da esclera (parte branca do olho), por exemplo `"#FFFFFF"`. Vazio = cor padrão do jogo. |
| `noEyebrows` | boolean / `false` | Esconde as sobrancelhas: não desenha a camada de sobrancelha e usa a textura `ssj3eyebrows_eye_N` do DMZ (a do SSJ3) por cima, escolhida pelo tipo de olho do jogador. |
| `eyeShape` | `"auto"` / `"angular"` / `"power50"` / `"power80"` / `"normal"` | Só com o mod **DMZ Blink** instalado. `"auto"` (padrão): o Blink decide pelo cabelo. `"angular"`: olhos angulares sempre. `"power50"`: angulares com 50% ou mais de liberação de poder (ex.: SSJ2). `"power80"`: angulares com 80% ou mais (ex.: SSJ Dominado e God). `"normal"`: olhos comuns sempre. Numa forma stack, o valor da stack vale mais que o da forma base. Substitui a antiga `angularEyes`. |
| `eyeliner` | boolean / `false` | Desenha o delineado nos olhos (usa a textura `ssj4_eyes_N` do DMZ, escolhida pelo tipo de olho do jogador). |
| `eyelinerColor` | texto / `"#000000"` | Cor do delineado. |
| `chargeKiAnimation` | `true` / `false` / `"overcharge"` | `false`: o jogador **não** faz a pose de carregar ki (fica parado). `"overcharge"`: usa a animação `base.ki_overcharge` ao carregar ki. |

## Exemplo

```json
"supersaiyan3": {
  "forceTiedTail": true,
  "noEyebrows": true
},
"supersaiyan4": {
  "forceLooseTail": true,
  "eyeliner": true,
  "eyelinerColor": "#B00000"
},
"supersaiyanblue": {
  "stackTintAffectsHairAndTail": true,
  "stackTintHairAndTailIntensity": 0.1,
  "stackTintColor": "",
  "stackTintIntensity": -1.0,
  "stackOutlinePrimaryColor": "#FF2A2A",
  "stackOutlineThicknessMultiplicator": 2.0,
  "stackOutlineColorMode": "gradient"
},
"masteredultrainstinct": {
  "chargeKiAnimation": false,
  "scleraColor": "#FFFFFF"
}
```

(O nome da forma é a chave do objeto dentro de `"forms"`; coloque as opções junto das outras, por exemplo perto de `"hideTail"`.)

Depois de salvar, use `/dmzreload config`.

## Observações

- **Ordem no arquivo:** se o DMZ regravar o arquivo (atualização de versão), as opções novas vão para o fim de cada forma, não ao lado do `hideTail`.
- **Olhos:** esclera, sobrancelha e delineado valem para o rosto de estilo humano/saiyajin. Raças com rosto próprio (Namekuseijin, Freeza etc.) não usam essas opções.
- **Delineado:** só aparece se existir `ssj4_eyes_N.png` para o tipo de olho do jogador (o DMZ já traz as do SSJ4).
- **Tinta do Kaio-ken:** a opção vai na forma **base**. Afeta o cabelo, a cauda desenhada na camada do corpo e as partes de raça (cauda, antenas). As sobrancelhas (cor do cabelo no rosto) também usam a tinta do cabelo/cauda. Os olhos continuam com a tinta normal.
- **Mixins:** o addon altera classes do DMZ 2.2. Se uma opção não fizer nada, veja o `logs/latest.log` e procure por `dmz_form_options` (o jogo abre mesmo se algum mixin falhar).
- Não foi testado dentro do jogo.

## Compatibilidade com o DMZ Face Animations (dmz-blink)

O dmz-blink troca o caminho da textura dentro de `renderColoredLayer`. Este addon desenha os olhos pelo mesmo método
(esclera, sobrancelha, delineado), então a piscada e os olhos angulares do dmz-blink devem continuar valendo com as
opções daqui. Com `noEyebrows` o addon nem desenha a camada de sobrancelha (que o dmz-blink troca por versões angulares/piscando) e ainda aplica o apagador do SSJ3 por cima. Não foi testado junto.

## Se o cabelo não mudar com a tinta

Ao carregar o jogo, procure no `logs/latest.log` a linha `hair/tail tint override is active`. Se ela aparece, o addon
está trocando a tinta do cabelo; se o cabelo continua igual, o estilo de cabelo provavelmente tem cores próprias por
mecha, que o DMZ não tinge. Se a linha não aparece, a opção não foi lida (confira a forma base e `/dmzreload config`).

## v1.1.2

- O cabelo agora recebe a tinta também quando o estilo tem **cor própria por mecha** (o DMZ ignora a tinta global nesse caso). Mechas que herdam a cor global não são tintadas duas vezes.

## v1.1.3

- Corrigido: os mixins do cabelo e das partes da raça não eram aplicados (o método era `static` e o do DMZ não é). Por isso a tinta nunca chegava no cabelo.

## v1.2.0 — opções da forma base para formas empilháveis (Kaio-ken)

As opções novas ficam na forma **base** (ex.: Blue) e dizem como uma forma empilhável (Kaio-ken) fica **em cima dela**. Nada muda se você não escrever as opções, e sem forma base ativa (Kaio-ken sozinho) vale a configuração da própria forma empilhável.

- **Pele:** `stackTintColor` e `stackTintIntensity`. Com `""` e `-1`, a pele usa a tinta da própria forma empilhável.
- **Cabelo, cauda e sobrancelhas:** continuam em `stackTintAffectsHairAndTail` e `stackTintHairAndTailIntensity`, sempre com a **cor** da forma empilhável.
- **Outline:** `stackOutlinePrimaryColor`, `stackOutlineThicknessMultiplicator` e `stackOutlineColorMode`. Quando uma delas está preenchida (cor diferente de vazio, multiplicador diferente de `1.0` ou modo diferente de vazio), o outline é o da própria forma empilhável, com estas trocas:
  - cor **primária** = `stackOutlinePrimaryColor` (vazio ou `"#"` = primária da forma empilhável);
  - espessura = espessura da forma empilhável × `stackOutlineThicknessMultiplicator` (cada nível do Kaio-ken multiplica o seu valor);
  - modo de cor = `stackOutlineColorMode` (vazio = o da forma empilhável).

  Cor secundária, fogo e brilho vêm sempre da forma empilhável, que precisa ter `outlineShader.enabled: true`. Com tudo no padrão, vale o comportamento original do DMZ.
- **Tinta x2 → x20:** cada nível do Kaio-ken é uma forma separada com seu próprio `tintIntensity`. Deixe `stackTintIntensity` e `stackTintHairAndTailIntensity` em `-1` para cada nível usar o seu. Um valor fixo vale para todos os níveis.
- Removidas as opções da 1.2.0 anterior (`tintColor` vazio, `primaryColor` vazio e `addToBaseOutline`).

Exemplo (na forma base):
```json
"stackTintColor": "",
"stackTintIntensity": -1.0,
"stackTintHairAndTailIntensity": -1.0,
"stackOutlinePrimaryColor": "#FF2A2A",
"stackOutlineThicknessMultiplicator": 2.0,
"stackOutlineColorMode": "gradient"
```


## Tint do cabelo, sobrancelha e cauda de uma forma (2.8.0)

Em qualquer forma (comum ou stack) dá para mudar só o tint do cabelo, sobrancelha e cauda, igual ao `stackTint*`:

```json
"hairTintColor": "#FFD700",
"hairTintIntensity": 0.6
```

Vazio (`""`) / `-1` = usa o tint da própria forma (o que ela já tem em `tintColor` / `tintIntensity`). `hairTintIntensity: 0` tira o tint do cabelo/cauda. O corpo continua com o tint normal da forma.

## Oozaru: a roupa se rasga (2.8.0)

Ao virar Oozaru a roupa inteira se desfaz (dissolve + pedacinhos caindo), exceto as armaduras saiyajins (lista `oozaruKeepClothes` no toml: bardock, broly, gine, king_vegeta, raditz, turles, vegeta_saiyan, vegetaz_armor, vegetanamek, vegetasuper). Desliga em `oozaruTearClothes`. Ao voltar, a roupa reaparece.
Também: as partículas agora só saem da camisa (tronco e braços) nas formas SSJ4, e nunca ficam maiores que as de um jogador normal.

## Tint acompanha a transformação (2.9.0)

O tint da pele, cabelo, sobrancelha e cauda agora segue o progresso da transformação do DMZ, como as cores do corpo: na transformação lenta (segurando G) ele vai mudando junto com a barra de carga, na instantânea e ao voltar faz a mesma transição curta do DMZ. Nos menus (V e X) a pré-visualização mostra o tint da forma normalmente.

## Ajustes visuais das formas, sem mexer nos JSON do DMZ (2.9.1)

O mod pode mudar **só a parte visual** das formas (cores do corpo, cabelo, olhos, aura, raios, tint, modelo, contorno e as opções do Better Visual Forms), sem tocar nos status, requisitos, custos nem maestria do DMZ.

Duas fontes, na mesma ordem de prioridade (a do config vence a do mod, campo a campo):

1. `src/main/resources/assets/dmz_better_visual_forms/visuals.json`, dentro do próprio mod (para quem quer distribuir os ajustes junto com o mod);
2. `config/dmz_better_visual_forms-visuals.json`, criado vazio na primeira vez e relido quando você salva (não precisa reiniciar).

Formato: a chave é a mesma do `forms.json` do addon (`race.dragonminez.<raça>.form.<grupo>.<forma>` ou `stack.<grupo>.<forma>`; `.*` no lugar da forma vale para o grupo todo) e o valor tem só o que quer mudar:

```json
{
  "race.dragonminez.saiyan.form.supersaiyan.supersaiyan": {
    "hairColor": "#FFD700",
    "auraColor": "#FFE066",
    "tintColor": "#FFAA00",
    "tintIntensity": 0.2
  },
  "stack.kaioken.*": { "tintColor": "#FF2020" }
}
```

Dá para colar o objeto inteiro da forma: status, requisitos, custos, drenos, maestria e afins são ignorados.

## Cores só suas na Customização: tint do cabelo e olhos do SSJ4 GT (2.10.0)

Na tela de Customização do personagem:

- **Cabelo:** com o **SSJ4 (GT)** na prévia (setas embaixo), aparece uma segunda caixa de cor ao lado da cor do cabelo: é o **tint** do cabelo, sobrancelha e cauda dessa forma.
- **Olhos:** a aba ganhou setas embaixo com só duas opções, **Base** e **SSJ4 (GT)**. Em SSJ4 (GT) as duas caixas de cor mudam a cor do olho dessa forma.

As caixas começam com a cor do JSON da forma (`hairTintColor`/`tintColor` e `eye1Color`/`eye2Color`) e o jogador pode mudar. A escolha vale **só para você**: fica em `config/dmz_better_visual_forms-player.json`, não altera o JSON da forma nem aparece para outros jogadores. A forma SSJ4 GT é a que usa o modelo `ssj4gt`.

## Voltar à forma base mais rápido (2.10.0)

O DMZ não sincronizava com o servidor na hora ao voltar à base por esse caminho; agora sincroniza como o Descend normal. (Em servidor dedicado o mod precisa estar também no servidor; no singleplayer já vale.)

## Novidades da 2.11.0

- **Roupa do Kaioken (stack) vence a da forma base**: se a stack tem roupa configurada em `forms`, ela é usada mesmo com SSJ ativo. Sem roupa na stack, vale a da forma.
- **Cores do SSJ4 GT por mundo e por jogador**: as cores da Customização agora valem só para o mundo (save ou servidor) e o jogador em que foram escolhidas. As cores antigas (globais) são ignoradas e precisam ser escolhidas de novo.
- **Overcharge**: os raios do surto, quando a forma não tem raios próprios, usam a cor da aura.
- **Peitoral +0,1 px** sobre a calça (armadura do Vegeta cortada).
- **`eyeShape`** (DMZ Blink) no lugar de `angularEyes`.

## SSJ Falso (2.12.0) – só visual

Ao se transformar numa forma listada em `falseForm.pairs` (`config/dmz_better_visual_forms-client.toml`), o jogador pode aparecer com a **aparência** de outra forma, por padrão `ssgrades:supersaiyan=falseform:falsesupersaiyan`. Aura, outline, olhos, tint, modelo, cabelo e animação vêm da forma falsa do próprio DMZ (lida na hora, então as suas alterações nela valem). Nome, poder, ki, drenos e maestria continuam os da forma original.

- `falseForm.enabled`: liga/desliga.
- `falseForm.pairs`: lista `"grupo:forma=grupo:forma"` (forma que sorteia = forma de aparência).
- `falseForm.maxChancePercent` (8) e `falseForm.zeroAtMastery` (40): `chance = maxChance × (1 − maestria / zeroAtMastery)`, 0% a partir de `zeroAtMastery`.
- Abaixo de `falseForm.alwaysCommonBelowMastery` (5%) de maestria a forma é sempre a comum, o que inclui o primeiro despertar. A aparência falsa nunca aparece nas prévias dos menus (criação de personagem, V, X). O cabelo também vem da forma falsa. O sorteio é refeito a cada transformação.
- Todos veem o mesmo resultado: o sorteio sai do UUID do jogador e do tempo do mundo, calculado em cada cliente.

**Roupa do SSJ Falso (2.12.3):** a roupa não é a do SSJ comum. O mod usa a entrada da forma falsa em `dmz_better_visual_forms-forms.json` (ex.: `"race.dragonminez.saiyan.form.falseform.falsesupersaiyan": "ssjfalse"`, ou `false` para a roupa original do DMZ). Sem entrada, procura sozinho uma pasta em `textures/armor/` com "false" no nome (addon ou resource pack); se não houver, fica a roupa original do DMZ.

## 2.13.0

- **SSJ Falso mais raro:** agora é uma referência escondida. A chance é de no máximo 8% (`falseForm.maxChancePercent`) logo depois dos 5% de maestria, e cai até 0% aos 40%.
- **Transição do SSJ Falso:** aura, olhos, tint da pele, cauda e sobrancelha também acompanham a carga da transformação (antes só mudavam o cabelo e a roupa).
- **Tiara das Joias de Controle:** a aparência do `restrainedsupersaiyan` (menos o tamanho do modelo) vai para o SSJ e o SSJ Mastered; o Ikari deixa de receber a do DMZ. Config em `tiara.enabled` e `tiara.pairs` (`"forma=aparência"`, a aparência pode ser `grupo:forma` ou só o nome).

## 2.14.0

- **Roupa da Tiara:** com a Tiara equipada, a roupa do SSJ/SSJ Dominado vira a do SSJ Restrained: a entrada da forma `restrainedsupersaiyan` em `dmz_better_visual_forms-forms.json` ou, sem ela, uma pasta de `textures/armor/` com o nome da forma ou que contenha "restrained" (ex.: `restrainedssj`). Sem nenhuma pasta, vale a roupa normal da forma. A roupa do SSJ Falso nunca é usada com a Tiara.
- **Removido** `fadeSleeves` (o "sumir da manga" do SSJ4 na transição).

## 2.14.1

- `hiddenFromSkillsMenu` (padrão `["restrainedsupersaiyan"]`): formas que não aparecem na árvore de formas do menu de habilidades. Cada item é `"grupo:forma"` ou só o nome da forma.

## 2.14.2

- A munhequeira (4 linhas de baixo dos braços) deixou de ser tratada à parte na transição: agora se dissolve como o resto da roupa.

## 2.14.3

- A roupa da Tiara (Restrained) deixou de vencer a do Kaioken: ordem agora é combinação forma+stack > stack > Tiara > forma.

## 2.15.0

- **Pelagem do SSJ4 (GT) (Customização, aba Cabelo, com o SSJ4 GT na prévia):** ao lado do tint do cabelo há uma caixa de cor de tint da pelagem (intensidade 0.2, como o cabelo) e um quadradinho preto: "Utilizar cor do cabelo para a pelagem" (marca de seleção quando ligado). Só o SSJ4 (GT); o Daima e o final não mudam. A cauda acompanha a pelagem. Vale só para o jogador e o mundo atuais.
- **Tecla da aura** (Controles, padrão `Y`): com aura aparecendo (permanente, do Estado de Aura ou de uma tecla anterior) ela some até a próxima transformação. Sem aura: `ALWAYS` liga a aura permanente (a mesma da roda de utilidades, precisa do Controle de Ki), `TEMPORARY` mostra por `auraStateSeconds` (10 s) e `DISABLED` por `auraKeyDisabledSeconds` (5 s). Enquanto carrega ki a tecla não faz nada.
- **Munhequeira:** as 4 linhas de baixo dos braços deixaram de ter a altura como critério na transição; agora somem espalhadas, como o resto, e não todas no final.

## 2.17.2

- **Contorno, tremor (causa real)**: no shader do DMZ o padrao das chamas depende do raio e da intensidade do fogo; qualquer mudanca deles (mesmo suave) faz o fogo "nadar". A suavizacao da 2.17.1 foi removida. Agora raio/fogo/modo trocam de uma vez e a transicao e feita por cores, brilho do corpo e opacidade.
- **Contorno ao voltar para a base**: o contorno da forma anterior desvanece (~0,8 s). Saindo da base ele aparece conforme a carga (lenta) ou em ~1 s (instantanea).
- **Olhos Descontrolados**: sem piscar na transformacao instantanea; ao fim da transformacao lenta a onda se firma na cor descontrolada e volta ao olho comum aos poucos (~1,5 s); o modo Temporario tambem volta em ~1,5 s.
- **Pedras ao Carregar Ki**: nova opcao no menu Visuais (toml `floatingRocks`) para remover as pedras que sobem ao carregar ki.

## 2.17.1

- **F4**: com o contorno "dormindo" o F4 ligava o efeito e aparecia uma mancha na tela (so em primeira pessoa). Agora o F4 nao liga o efeito enquanto ninguem tem contorno. / F4 no longer wakes the sleeping outline shader (it drew a stale blotch).
- **Segunda camada da aura na transicao**: usa a aura escolhida pelo jogador (antes saia a suave).
- **Contorno**: valores suavizados por quadro (acaba o tremor ao trocar de forma); saindo da forma base o contorno cresce durante a carga (e em ate ~1,2 s nas transformacoes instantaneas). O "de baixo para cima" nao e possivel sem trocar o shader do DMZ.
- **Olhos Descontrolados** (por forma):
  - `uncontrolledEyes`: `false` (olho comum), `true` (descontrolado conforme o modo do menu; calmo = comum) ou `"always"` (sempre descontrolado, para formas totalmente descontroladas como Full Power / SSJ Falso).
  - `uncontrolledEyesOnTransform` (true/false): na hora de se transformar a cor pisca, em onda, entre o olho comum e o descontrolado.
  - Voar (Voo de busca) nao deixa mais os olhos descontrolados no modo Temporario.

## 2.17.0

**Contorno (outlineShader)**
- Menos travadas: o shader fica carregado enquanto "Contornos de Transformacao" estiver ligado (dorme quando ninguem tem contorno, como o F4 faz) e carrega uma vez ao entrar no mundo. O F5 nao descarrega mais o shader. / The outline shader is kept loaded (sleeping when unused) instead of being reloaded on every transformation and every F5.
- Por que o F4/F5 se comportavam assim: o F4 so "pausa" o desenho do efeito (por isso nao trava); o F5 descarregava o efeito e o DMZ carregava de novo, o que religava o efeito que o F4 tinha desligado.
- Transicao entre contornos: na transformacao lenta o contorno vai do atual para o da proxima forma; na instantanea (e ao terminar) muda em ~0,6 s.
- "Contornos de Transformacao" no menu agora e Desativado / Reduzido / Sempre Ativo (Reduzido = ao transformar por `outlinesSeconds` segundos e com a aura de ki). Toml: `outlines`, `outlinesSeconds`.

**Aura**: a segunda camada de aura (extraAura*) aparece aos poucos na transformacao lenta (ex.: SSJ -> Blue), como ja acontecia com o Kaioken.

**Olhos Descontrolados**
- Opcao nova nas formas: `uncontrolledEyes` (true/false). A cor descontrolada é sempre branca. `eye1Color`/`eye2Color` continuam sendo o olho comum.
- Menu: Olhos Descontrolados = Desativado / Temporario / Sempre Ligado. Temporario: olho descontrolado na hora ao transformar e enquanto a aura de ki estiver em uso (e `uncontrolledEyesSeconds` s depois); volta devagar (~3 s) ao olho comum.
- A cor pisca entre a cor antiga e a nova ao se transformar numa forma de olhos descontrolados (`uncontrolledEyesFlicker`).

## 2.16.1

- **Aura ao Carregar Ataques**: agora a cor do ataque (Galick Ho roxo) aparece de verdade na aura principal; o DMZ desenha a aura por outro caminho, que a 2.16.0 nao alcancava. A aura do Kaioken continua como era. / **Aura While Charging Attacks** now really recolors the main aura.
- **Tecla da aura (Y)**: corrigido o "3 apertos". O segundo aperto ligava a aura permanente de verdade sem querer. / Fixed the 3-press bug.
- **Menu Visuais**: "Legendas em Atalhos" e "Aura ao Carregar Ataques" usam os botoes ON/OFF do DMZ; nova ordem (Legendas, Aura ao Carregar, Estado de Aura Ativa, Estado de Aura ao Transformar, Raios em Transformacoes); "Raios das Transformacoes" virou "Raios em Transformacoes".

## 2.16.0

- **Tecla da aura (`Y`):** um aperto liga, outro desliga (também desliga a aura vinda do Estado de Aura ao Transformar). Quanto tempo fica ligada: **Estado de Aura Ativa** (menu Visuais ou `auraKeyDuration`): 2 s, 5 s, 10 s ou Sempre Ativo (aura permanente da roda de utilidades). Não depende mais de "Estado de Aura ao Transformar".
- **Aura ao Carregar Ataques** (`auraOnChargeAttacks`): a aura liga sozinha enquanto você segura um ataque de Ki e para quando ele é lançado. Com a opção ligada, a aura principal usa a cor do ataque nos ids de `auraOnChargeColored` (padrão: `galick_gun`, roxo); a aura secundária do Kaioken não muda.
- **Legendas em Atalhos** (`keyHints`): liga/desliga as mensagens dos atalhos deste mod.
- **Troca de roupa:** o cache de transições agora descarta as mais antigas em vez de passar para a troca direta, e o motivo de uma troca direta vai para o log (`troca direta de roupa`).

## 2.18.0
- Olhos descontrolados: a cor é sempre branca (removidos `uncontrolledEye1Color`/`uncontrolledEye2Color`). Entre duas formas com `uncontrolledEyes: "always"` (ex.: SSJ Híbrido → Full Power) os olhos não piscam mais; Grade 3 / Rage continuam com a transição.
- DMZ Blink: olhos angulares enquanto carrega Ki ou se transforma (qualquer forma); no voo etc. segue a regra normal.
- Pelagem SSJ4 (GT): só muda o GT (Daima intacto), a cauda acompanha, tint 0.2 e quadradinho "Utilizar cor do cabelo para a pelagem". Os botões antigos (Vermelha/Cor do cabelo e brilho) foram removidos.

## 2.18.1
- Corrigido erro de compilacao na Customizacao (quadradinho da pelagem).

## 2.18.2
- Customização do SSJ4 (GT), aba Cabelo: ordem cabelo / tint do cabelo / tint da pelagem, e dois quadradinhos menores: "Utilizar cor do cabelo para a pelagem" e "Desativar tints" (cabelo e pelagem sem tint, cores originais).
- Aba Olhos do SSJ4 (GT): botão "=" entre os dois olhos (copia a cor do olho 1 para o olho 2).
- A forma Absorção do Glind não é mais tratada como SSJ4 (GT) na Customização (olhos, tint, pelagem).
- Ao criar um personagem novo (tela de escolha de raça), as escolhas de customização do SSJ4 (GT) são apagadas.
- Olhos descontrolados: o branco não passa mais pela mistura gradual de cores (só o olho da forma faz essa transição); a piscada agora é seca.

## 2.18.3
- Kaio-ken: a aparência entra de uma vez ao se transformar (sem transição gradual).
- Forma Mística (stack): usa a aura 3D escolhida pelo jogador (antes ficava sempre na Suave).
- Mão em primeira pessoa: o tint da forma agora faz a transição, como no corpo.
- Olhos descontrolados: a 1ª piscada branca não fica mais acinzentada.
- Customização SSJ4 (GT): caixas de cor e quadradinhos mais para o centro, fora da barra de rolagem.
