# Souls Moves (Forge 1.20.1)

## Como compilar
1. Baixe o MDK do Forge 1.20.1 e extraia numa pasta.
2. Apague a pasta `src` do MDK e copie este projeto por cima (substitua os arquivos).
3. Com Java 17: `gradlew runClient` para testar ou `gradlew build` para gerar o jar em `build/libs`.
4. No jogo normal, instale junto o Player Animator (Forge 1.20.1). O bendy-lib é opcional e faz cotovelos e joelhos dobrarem.
Num servidor dedicado, o Player Animator só é necessário nos clientes.

## Controles
| Ação | Tecla |
|---|---|
| Ataque leve (combo) | Clique esquerdo |
| Ataque pesado | R |
| Rolamento | Alt esquerdo (usa a direção do WASD) |

Olhando para um bloco ao alcance, o clique esquerdo minera normalmente.

## Ajustes
- Tempos, dano, stamina e arco: `Move.java`.
- Poses: `anim.py` (rode `python3 anim.py` para regerar os JSON). O `length` precisa bater com o do `Move.java`.

## Limitações desta versão
Sem parry, sem mira travada (lock-on) e sem animações de andar/correr. Só `SwordItem` e `AxeItem`.
