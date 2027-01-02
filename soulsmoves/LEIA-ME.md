# Souls Moves 0.2 (Forge 1.20.1)

Combate soulslike / hack'n slash, sem estamina.

## Como compilar
- **GitHub Actions:** envie o conteúdo desta pasta para a raiz do repositório (mantendo as pastas, inclusive `.github`).
  Baixe o jar em Actions > build > Artifacts.
- **No PC:** use o MDK do Forge 1.20.1 com este projeto por cima e rode `gradlew build` (Java 17).

Instale junto o **Player Animator** (Forge 1.20.1). O **bendy-lib** é opcional (dobra cotovelos e joelhos).

## Controles
| Comando | Golpe |
|---|---|
| Clique esquerdo (repetido) | Combo: espada 5 golpes, machado 4 |
| R | Pesado (espada: estocada; machado: ciclone) |
| R, R (espada) | Estocada + corte que lança o alvo |
| Correndo + clique | Investida |
| No ar + clique | Mergulho com impacto em área |
| Alt esquerdo + WASD | Rolamento |
| Alt esquerdo parado | Recuo |
| Clique/R durante a esquiva | Contra-ataque |

No chão, parado e olhando para um bloco, o clique minera normalmente.
Em primeira pessoa a visão é a do jogo normal (só o balanço da mão); animações e rastro aparecem em terceira pessoa (F5).
O rastro é azulado na espada, laranja no machado e roxo em armas encantadas.

## Espada longa
Sem escudo usa as duas mãos; com escudo na mão esquerda usa um moveset de uma mão, além de posturas paradas próprias.
Essas animações vêm de `espada_longa.py` (precisa de numpy e scipy), que não altera o `Move.java`.
Não rode o `anim.py` sem antes atualizá-lo: ele está atrás do `Move.java` e apagaria golpes (duplas, lança, arco e espada longa).

## Lança
Mesmo esquema: duas mãos sem escudo, uma mão com escudo, e postura parada. Geradas por `lanca.py`
(precisa do `espada_longa.py` ao lado).

## Katana
Sempre de duas mãos, com golpes próprios (`katana_*`), gerados por `katana.py`. Com a `armas:katana`, o botão
direito fica para os cortes no ar do mod "armas" (sem defesa/parry).

## Ajustes
Poses, tempos, dano e alcance ficam em `anim.py`. Rode `python3 anim.py` para regerar os JSON e o `Move.java`.
