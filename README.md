# SpaceFight-JavaFX (SpaceFX)

A 2.5D pixel-style vertical space shooter made with **JavaFX**. Fly one of three ships, alone or with a friend on the same keyboard, fight through waves, beat a boss at the end of every stage and pick a new skill after each one.

**English | [中文](#中文说明)**

> **This is a university group assignment.** SpaceFX was made by a group of students for a Java / JavaFX (OOP) course. The code is public **for reference and study only**. Commercial use is not allowed. See [License](#license).
>
> **Music and sound effects are NOT included** in this repository because of copyright. To hear sound you have to download or find your own music and sound effects and put them in the `assets` folder (see [Audio](#audio)). The game still starts and runs without them, it is just silent.

## Features

- 3 playable ships with different weapons, unlocked by playing
- Single player and **local co-op** (2 players, one keyboard)
- 3 stage themes that repeat forever with tougher enemies, each with its own boss
- 10 skills (7 active, 3 passive) picked after every boss
- Save slots (3), leaderboard (top 10), settings, rules screen, pause menu
- All effects are sprite-sheet animations, all numbers live in one file (`Balance.java`)

## Game rules

### Goal
Survive as long as you can and score as high as you can. Enemies fall from the top. When your score reaches the next boss threshold (1500 points for the first boss, then +500 more each stage) the stage boss arrives. Beat it to clear the stage, get a stat bonus and choose a new skill. Then the next stage starts.

### Controls

| | Solo | Co-op P1 | Co-op P2 |
|---|---|---|---|
| Move | WASD or arrow keys | WASD | Arrow keys |
| Fire | Space or Enter | Space | Enter |
| Skills 1 / 2 / 3 | 1 / 2 / 3 | 1 / 2 / 3 | `,` / `.` / `/` |

`Esc` = pause (save / settings / quit to menu), `F11` = fullscreen.

### Ships

| Ship | Weapon | Notes |
|---|---|---|
| **Standard Fighter** | Single tracer bullets | Baseline stats, unlocked from the start |
| **Laser Interceptor** | Piercing lightning bolts, a bit faster than the standard ship | Can't move while firing. More HP and speed. Unlock: clear stage 3 once |
| **Artillery Gunship** | Heavy shells. 10 shots in a row, then it overheats for 1.5 s. A shell has a 1 in 3 chance to split into 5 homing missiles (same damage as the shell) when it hits | Most HP. Unlock: clear stage 3 with the Laser Interceptor |

### Stages and enemies

| Stage | Normal enemies | Elite | Boss |
|---|---|---|---|
| 1 | Grunts, snake formations, laser ships (can't be shot, a red line warns you before the beam) | Elite warship (shoots fans, then rams you) | **Warlord** |
| 2 | Eyeballs, ghosts (can't be hurt while faded) | Bat elite (shoots fans, splits off diving bats) | **Watcher** (giant eye: lock-on bursts, dashes, rings, lasers) |
| 3 | Jellyfish, skulls, ghosts | Dark bat elite | **Skull King** (skull bullets, fan, fire rain, meteor rows with a gap, dash, black holes) |

Falling meteors appear in every stage. After stage 3 the themes repeat with more health, more damage and faster attacks. From stage 4 on the bosses combine attacks.

### Items

- **Heart**: heals you
- **Mana star**: +1 mana (skills cost mana)
- **Shield**: raises your defense (less damage from hits)

Elites always drop all three. Every boss gives each living player two energy orbs and a stat bonus.

### Skills

After every boss each player gets three random skill cards (at most one passive per set) and may also **skip**. You have 3 slots. Picking a skill you already have levels it up (max level 3). Casting costs 1 mana.

| Skill | Effect |
|---|---|
| Nova Burst | Hits every enemy on screen for 3/4/5x ATK and wipes enemy bullets |
| Smite Storm | Lightning strikes the 6/8/10 toughest enemies for 6x ATK (boss first) |
| Annihilation Beam | Giant beam for 3/4/5 s, wipes bullets, you can keep moving |
| Overdrive | Fire rate x2 and +50% damage for 6/8/10 s |
| Chrono Field | Enemies and their bullets slow to 30% (bosses 50%) for 4/6/8 s |
| Aegis Field | Blocks the next hit, then 3/4/5 s untouchable |
| Repair Pulse | Heals 40/60/80% max HP and 2 s invulnerability (level 3 heals your partner too) |
| Vampiric Core (passive) | Kills heal you; elites and bosses heal 10% |
| Mana Siphon (passive) | Free mana every 15/10/6 kills |
| Arcane Reservoir (passive) | Max mana +1/+2/+3 (up to 6) |

### Co-op

Two players share the screen. If one player goes down the other keeps fighting; the fallen player comes back (half health) when the boss is defeated. The run ends when both are down. If both pick the same ship, player 2 gets a different color.

### Saving

Single player runs can be saved to one of 3 slots from the pause menu during normal combat (not during a boss). Use **Continue** in the main menu to load. Unlocked ships and the leaderboard are stored in the `.spacefx` folder in your home directory.

## Run it

Requirements: **JDK 21 or newer** and the **JavaFX SDK** (same major version), for example from [openjfx.io](https://openjfx.io/).

**Eclipse**
1. Create a Java project and copy `src` and `assets` into it (`assets` must be a source/class path folder). The FXML layouts are inside `src/ui` next to their controllers.
2. Add the JavaFX jars to the *Modulepath*.
3. Run `application.Main` with the VM arguments
   `--module-path "<path-to-javafx>/lib" --add-modules javafx.controls,javafx.fxml,javafx.media`

**Command line (example)**
```
javac -d out --module-path <javafx>/lib --add-modules javafx.controls,javafx.fxml,javafx.media $(find src -name "*.java" ! -name module-info.java)
java -cp out:src:assets --module-path <javafx>/lib --add-modules javafx.controls,javafx.fxml,javafx.media application.Main
```

The game looks for its pictures in `assets`. Pictures that are missing are replaced by simple shapes and missing sounds stay silent, so it still starts.

### Audio

Music and sound effects are not in this repository (copyright). If you want sound, download or find your own files and put them in the folders and under the names listed in `src/engine/AudioManager.java` (the `Track` and `Sfx` enums). Our own music came from the links in [Credits](#credits).

## Project structure

```
src/
  application/   Main, AppController (screens, game loop)
  engine/        GameSession, GameWorld, WaveSpawner, CollisionSystem, Difficulty, Balance,
                 AudioManager, EffectSystem, SkinLibrary, GameStorage ...
  model/         GameEntity -> PlayerShip, Enemy (-> bosses, critters), Projectile, PickupItem,
                 Weapon (strategy), Skill, ShipType, GameRecords
  ui/            one controller per screen + its FXML layout
assets/          sprites (music and sound effects are not included)
```

## Credits

- Visual effects: **Pixel effects (pixelfx)** by Patch, <https://patch.gg/patch/pixel-effects> (MIT license). Only the sprite-sheet playback and the way effects are used are our own work.
- Music (not included in this repository, belongs to the original creators; this is where we found ours):
  - <https://www.youtube.com/watch?v=sPJGMe99p7Q>
  - <https://www.youtube.com/watch?v=j1szGYo3avI>
  - <https://www.youtube.com/watch?v=zaVKV1oPh0s>
  - <https://www.youtube.com/watch?v=uL9DR8Vag4w>
  - <https://www.youtube.com/watch?v=R3O6HLfQgmA>

## License

Copyright (c) 2026 the SpaceFight-JavaFX group. All rights reserved except as stated in [LICENSE](LICENSE):

- You may read, run and learn from the code and use it as a reference.
- You may **not** use it, or any part of it, for commercial purposes, and you may not sell it or redistribute it as your own work.
- If you hand in work for a course, do not copy this project as your own; that is plagiarism.
- Third-party material (pixelfx effects, music, any other asset) stays under its own license and is **not** covered by this one.

The game is provided "as is", without warranty of any kind.

---

## 中文说明

**[English](#spacefight-javafx-spacefx) | 中文**

> **这是我们的小组作业。** SpaceFX 由一个学生小组为 Java / JavaFX（面向对象）课程制作。代码公开仅供**参考和学习**，**禁止商业使用**，详见[许可证](#许可证)。
>
> **由于版权问题，本仓库不包含音乐和音效。** 如果想要声音，需要自己下载或寻找音乐和音效，放进 `assets` 文件夹（见[音频](#音频)）。没有这些文件游戏也能正常启动和游玩，只是没有声音。

SpaceFX 是一款用 **JavaFX** 制作的 2.5D 像素风竖版太空射击游戏。可以选择三艘飞船，单人或在同一个键盘上双人合作，闯过一波波敌人，每一关的末尾打败 Boss，并在每个 Boss 之后选择一个新技能。

### 特色

- 3 艘武器各不相同的飞船，通过游玩解锁
- 单人模式和**本地双人合作**（2 名玩家共用一个键盘）
- 3 种关卡主题无限循环，敌人越来越强，每种主题都有自己的 Boss
- 10 个技能（7 个主动，3 个被动），每次击败 Boss 后选择
- 3 个存档位、前 10 名排行榜、设置、规则页面、暂停菜单
- 所有特效都是精灵图动画，所有数值都集中在一个文件里（`Balance.java`）

### 游戏规则

**目标：** 尽可能活得久、拿到高分。敌人从屏幕上方落下。分数达到下一个 Boss 的门槛时（第一个 Boss 是 1500 分，之后每一关多 500 分），本关 Boss 出现。打败它即通关，获得属性奖励并选择一个新技能，然后进入下一关。

**操作**

| | 单人 | 双人 P1 | 双人 P2 |
|---|---|---|---|
| 移动 | WASD 或方向键 | WASD | 方向键 |
| 开火 | 空格或回车 | 空格 | 回车 |
| 技能 1 / 2 / 3 | 1 / 2 / 3 | 1 / 2 / 3 | `,` / `.` / `/` |

`Esc` = 暂停（存档 / 设置 / 回主菜单），`F11` = 全屏。

**飞船**

| 飞船 | 武器 | 说明 |
|---|---|---|
| **标准战机** | 单发曳光弹 | 属性均衡，一开始就可用 |
| **激光拦截机** | 穿透闪电弹，射速比标准战机稍快 | 开火时不能移动；血量和速度更高。解锁：通关第 3 关一次 |
| **炮击炮艇** | 重型炮弹。连续 10 发后过热 1.5 秒。炮弹命中时有 1/3 几率分裂成 5 枚追踪导弹（伤害与炮弹相同） | 血量最高。解锁：用激光拦截机通关第 3 关 |

**关卡与敌人**

| 关卡 | 普通敌人 | 精英 | Boss |
|---|---|---|---|
| 1 | 杂兵、蛇形编队、激光舰（打不中，光束出现前会有红线预警） | 精英战舰（扇形射击，然后冲撞） | **Warlord** |
| 2 | 眼球怪、幽灵（变淡时不会受伤） | 蝙蝠精英（扇形射击，分裂出俯冲的小蝙蝠） | **Watcher**（巨眼：锁定弹幕、冲刺、环形弹、激光） |
| 3 | 水母、骷髅、幽灵 | 暗黑蝙蝠精英 | **Skull King**（骷髅弹、扇形弹、火雨、带缺口的陨石排、冲刺、黑洞） |

每一关都会有陨石落下。第 3 关之后主题循环，敌人血量、伤害和攻击速度都会提高。从第 4 关起 Boss 会组合使用多种攻击。

**道具**

- **爱心**：回复生命
- **魔力星**：+1 魔力（释放技能需要魔力）
- **护盾**：提高防御（受到的伤害更少）

精英必定掉落三种道具。每个 Boss 会给每名存活的玩家两颗能量球和属性奖励。

**技能**

每次击败 Boss 后，每名玩家会得到三张随机技能卡（每组最多一张被动技能），也可以选择**跳过**。一共 3 个技能槽，选到已有的技能会升级（最高 3 级）。释放一次消耗 1 点魔力。

| 技能 | 效果 |
|---|---|
| Nova Burst | 对屏幕上所有敌人造成 3/4/5 倍攻击力的伤害，并清除敌方子弹 |
| Smite Storm | 闪电劈中血量最高的 6/8/10 个敌人，每个 6 倍攻击力（优先 Boss） |
| Annihilation Beam | 持续 3/4/5 秒的巨型光束，清除子弹，期间可以继续移动 |
| Overdrive | 射速 ×2、伤害 +50%，持续 6/8/10 秒 |
| Chrono Field | 敌人和敌方子弹减速到 30%（Boss 为 50%），持续 4/6/8 秒 |
| Aegis Field | 完全挡下下一次攻击，之后 3/4/5 秒内无敌 |
| Repair Pulse | 回复 40/60/80% 最大生命，并获得 2 秒无敌（3 级时也治疗队友） |
| Vampiric Core（被动） | 击杀回血；精英和 Boss 回复 10% |
| Mana Siphon（被动） | 每击杀 15/10/6 个敌人获得 1 点魔力 |
| Arcane Reservoir（被动） | 最大魔力 +1/+2/+3（上限 6） |

**双人合作：** 两名玩家共用一个屏幕。一人倒下后另一人继续战斗，倒下的玩家会在 Boss 被击败后以一半生命复活。两人都倒下则游戏结束。如果两人选了同一艘飞船，P2 的颜色会不同。

**存档：** 单人模式可以在普通战斗中（Boss 战除外）从暂停菜单存到 3 个存档位之一，在主菜单点击 **Continue** 读取。已解锁的飞船和排行榜保存在用户目录下的 `.spacefx` 文件夹。

### 运行方法

需要 **JDK 21 或更高版本** 和同一主版本的 **JavaFX SDK**，例如从 [openjfx.io](https://openjfx.io/) 下载。

**Eclipse**
1. 新建 Java 项目，把 `src` 和 `assets` 复制进去（`assets` 要设为源码/类路径文件夹）。FXML 布局文件就在 `src/ui` 里，和对应的控制器放在一起。
2. 把 JavaFX 的 jar 加到 *Modulepath*。
3. 运行 `application.Main`，VM 参数：
   `--module-path "<javafx路径>/lib" --add-modules javafx.controls,javafx.fxml,javafx.media`

**命令行（示例）**
```
javac -d out --module-path <javafx>/lib --add-modules javafx.controls,javafx.fxml,javafx.media $(find src -name "*.java" ! -name module-info.java)
java -cp out:src:assets --module-path <javafx>/lib --add-modules javafx.controls,javafx.fxml,javafx.media application.Main
```

游戏会到 `assets` 里找图片。缺少的图片会用简单图形代替，缺少的声音则保持静音，所以游戏依然能启动。

#### 音频

音乐和音效不在本仓库中（版权原因）。如果想要声音，请自己下载或寻找文件，按 `src/engine/AudioManager.java` 里 `Track` 和 `Sfx` 枚举列出的文件夹和文件名放好。我们自己使用的音乐来自下面[致谢](#致谢)里的链接。

### 项目结构

```
src/
  application/   Main、AppController（界面切换、游戏循环）
  engine/        GameSession、GameWorld、WaveSpawner、CollisionSystem、Difficulty、Balance、
                 AudioManager、EffectSystem、SkinLibrary、GameStorage ...
  model/         GameEntity -> PlayerShip、Enemy（-> Boss、小怪）、Projectile、PickupItem，
                 Weapon（策略模式）、Skill、ShipType、GameRecords
  ui/            每个界面一个控制器 + 对应的 FXML 布局
assets/          精灵图（不含音乐和音效）
```

### 致谢

- 视觉特效：**Pixel effects (pixelfx)**，作者 Patch，<https://patch.gg/patch/pixel-effects>（MIT 许可证）。精灵图的播放方式和特效在游戏中的使用方法是我们自己完成的。
- 音乐（不包含在本仓库中，版权属于原作者；以下是我们找到音乐的地方）：
  - <https://www.youtube.com/watch?v=sPJGMe99p7Q>
  - <https://www.youtube.com/watch?v=j1szGYo3avI>
  - <https://www.youtube.com/watch?v=zaVKV1oPh0s>
  - <https://www.youtube.com/watch?v=uL9DR8Vag4w>
  - <https://www.youtube.com/watch?v=R3O6HLfQgmA>

### 许可证

版权所有 (c) 2026 SpaceFight-JavaFX 小组。除 [LICENSE](LICENSE) 中声明的内容外，保留所有权利：

- 你可以阅读、运行、学习这些代码，并把它们作为参考。
- 你**不可以**将它或其中任何部分用于商业目的，也不可以出售，或当作自己的作品再分发。
- 如果你要交课程作业，请不要把本项目当成自己的作品抄袭，那属于抄袭行为。
- 第三方素材（pixelfx 特效、音乐以及其他素材）仍然遵守它们各自的许可证，**不**在本许可证范围内。

本游戏按“原样”提供，不附带任何形式的担保。
