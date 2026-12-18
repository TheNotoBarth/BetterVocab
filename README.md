# 更好的背词mod

适用于 Steam 版《杀戮尖塔》一代。单词卡是独立界面，直接调用游戏的卡框、洞见插画、字体、音效和瞄准箭头素材。它不会进入任何牌堆、出牌队列或出牌记录。随机选词使用独立随机源，背词不消耗爬塔的随机数。

## 使用

1. 在创意工坊订阅 [ModTheSpire](https://steamcommunity.com/sharedfiles/filedetails/?id=1605060445) 和 [BaseMod](https://steamcommunity.com/sharedfiles/filedetails/?id=1605833019)。从源码安装时，先按下方「构建」生成 `workshop/content/BetterVocab.jar`，再将它放入游戏目录的 `mods` 文件夹。
2. 从 Steam 选择带模组启动，在启动器勾选 BaseMod 和「更好的背词mod」。从主菜单的「模组」进入本模组的设置。
3. 每回合发牌前会出现词卡。答完或按 Esc 跳过剩余词卡后，游戏继续发牌。已提交的评分会保留。

## 作答

- 按住词卡查看释义，长释义在卡片侧边展开。拖向「认识」「模糊」「忘记」，松手提交。右键或在选区外松手可取消。多张卡可以按任意顺序作答。
- 只剩一张卡时，可以直接点击评分按钮。鼠标悬停、拖动瞄准和键盘选中都会预览下次复习。当天还要巩固时显示「今日12%」这样的提示，百分比与提交后「已学」中的记忆进度一致。跨日复习显示间隔天数，标记熟知的词显示「暂停复习」。
- 键盘沿用游戏的按键设置和卡牌快捷键显示选项。默认按 1–9、0 拿起对应词卡，也可以用 ← / → 选卡、Enter 拿起。拿起后用 ← / → 切换评分，Enter 提交，也可直接用鼠标点击目标。按 ↓ 或再按同一选牌键放下词卡。

## 设置

- 默认开启回合背词，每日 50 词，复习优先，新学与复习合计，达标后继续。关闭右上角「回合背词」可暂停。每日设为 0 时只复习。
- 默认每回合 1 词并开启怪物联动，实际词量等于设置值乘以弹卡时的存活怪物数。关闭联动后按固定词量出卡。剩余词不足时按实际可用数量展示，同一批中没有重复词。
- 「仅新学」只统计新词。「新学 + 复习」统计当天首次作答的不同单词。当天的重复巩固不额外占用指标。达标即停时，未评分的单词不记为已学。选择继续背词时，达标后先处理到期复习，再补充新词。
- 「清空背词数据」确认后删除已选、已学、移出记录和学习统计，保留当前词书与偏好。

## 选词与统计

- 默认四级。点击词书名称可切换词书。在「未选」「已选」「全部」中点单词或右侧释义查看全文，点左侧复选框加入或取消待学队列。已学词也可以勾选，加练一次。取消勾选保留原有记忆。
- 「顺选」「随机」补足今日新词名额。新词优先使用手选和粘贴队列，其余从词书按词频补齐。「只学已选」关闭自动补词。
- 在「选词」页按 Ctrl+V 或点「粘贴优先词」，**每行一个单词或短语**。忽略大小写、空行和多余空白，预览后点「加入优先词」。重复、已学和未收录的项目不会加入。可直接复制下面三行。

```text
apple
take off
in spite of
```

- 「已学」左侧的百分比按最近一次排定的完整复习间隔计算，按对数刻度显示，越长越高。间隔 1 天为 12%，7 天为 35%，30 天为 58%，满 365 天为 100%。两次排期之间数值保持不变，到期仍会复习。「标记熟知」暂停自动复习并显示金色 100%，可恢复。「移出记忆」保留历史统计、清除该词进度，此后需重新选词才会学习。
- 「统计」按天显示首次反馈，或切换至「复习 / 新学」。悬停查看当天明细，灰色为今日计划剩余词数或未来到期数。
- 学习时长从本次弹卡开始，在每次提交评分时累计。每批共用上限，实际弹出几张卡就最多记几分钟。达到上限仍可作答。按 Esc 跳过时，只保留已提交的时长。
- 学习记录跨局、跨词书共享。Windows 默认保存在 `%LOCALAPPDATA%\ModTheSpire\BetterVocab\study.json`，按电脑本地日期换日，与爬塔存档分开。

## 复习依据

参照[墨墨背单词使用帮助](https://www.maimemo.com/help30)与[记忆算法更新日志](https://memodocs.maimemo.com/docs/maimemo-algorithm-updates)。当天第一次反馈决定跨日间隔。「认识」结束当天练习。「模糊」和「忘记」分别隔 5 个、2 个其他词再出现，剩余词不足时提前巩固。后续反馈只改当天队列。

跨日使用 Ye、Su、Cao 在 KDD 2022 发表的 [A Stochastic Shortest Path Algorithm for Optimizing Spaced Repetition Scheduling](https://doi.org/10.1145/3534678.3539081) 中的 [DHP 模型与公开参数](https://github.com/maimemo/SSP-MMC/blob/main/model/utils.py)。用词频估算初始难度，根据实际间隔和个人回忆结果更新记忆半衰期。85% 目标保留率、首次一日先验、模糊反馈的几何平均与 4 天上限、忘记次日复习和日内间隔是本模组的本地策略。它不连接墨墨，也未使用其线上个性化参数。

## 构建

Windows 下使用 Python 3、支持 `--release 8` 的 JDK 和本机游戏、ModTheSpire、BaseMod。项目根目录运行以下命令。首次构建会用系统 curl 下载固定版本的 [ECDICT](https://github.com/skywind3000/ECDICT) 并校验，索引缓存在 `build/dictionary`，游戏中查词完全离线。

```powershell
python -X utf8 tools/build.py --test
```

可用 `--game "D:\SteamLibrary\steamapps\common\SlayTheSpire"` 指定游戏路径。输出为 `workshop/content/BetterVocab.jar`。词书取自 ECDICT 的考试和牛津标签。若已有对应 CSV，先运行 `python -X utf8 tools/dictionary.py "词典路径\ecdict.csv"` 可离线建索引。第三方许可位于 `resources/licenses` 并随 JAR 分发。

## 创意工坊

登录 Steam，按提示接受[创意工坊协议](https://steamcommunity.com/sharedfiles/workshoplegalagreement)。构建后直接使用已有的 `workshop` 工作目录，里面有页面文案 `config.json`、封面 `image.jpg` 和仅含成品 JAR 的 `content`。

在项目根目录或上传包解压目录打开 PowerShell，将游戏路径换成自己的安装目录，再运行[游戏自带上传器](https://steamcommunity.com/sharedfiles/filedetails/?id=1767940979)。

```powershell
$workspace = (Resolve-Path -LiteralPath '.\workshop').Path
Set-Location -LiteralPath 'D:\SteamLibrary\steamapps\common\SlayTheSpire'
.\jre\bin\java.exe "-Dfile.encoding=UTF-8" -jar .\mod-uploader.jar upload -w "$workspace"
```

首次上传默认为私密。保留上传器写回 `workshop/config.json` 的 `steamPublishedID`，检查页面和封面，将 ModTheSpire 与 BaseMod 添加为必需物品。确认后把同一文件中的 `visibility` 改为 `public`，在游戏目录重跑最后一行。后续更新沿用这个目录和 ID，替换 JAR、更新 `changeNote` 后再次上传。
