# 更好的背词mod

适用于 Steam 版《杀戮尖塔》一代。单词卡是独立界面，直接调用游戏的卡框、洞见插画、字体、音效和瞄准箭头素材。它不会进入任何牌堆、出牌队列或出牌记录。

## 使用

1. 在创意工坊订阅 [ModTheSpire](https://steamcommunity.com/sharedfiles/filedetails/?id=1605060445) 和 [BaseMod](https://steamcommunity.com/sharedfiles/filedetails/?id=1605833019)。本地安装时，把 `workshop/content/BetterVocab.jar` 放入游戏目录的 `mods` 文件夹。
2. 从 Steam 选择带模组启动，在启动器勾选 BaseMod 和「更好的背词mod」。从主菜单的「模组」进入本模组的设置。
3. 每个玩家回合开始时，按住中央单词卡查看释义。拖动鼠标瞄准下方的「认识」「模糊」或「忘记」。卡片会朝亮起的选项轻微偏移，松手确认。松在选区外或点右键可取消瞄准。Esc 跳过本次背词，不评分，正常进入玩家回合。

## 选词与统计

- 默认四级，每日 50 词。先复习到期词，再按队列学习手选或粘贴的词，余量由词书按词频顺序补齐。「只学已选」关闭自动补词。调至 0 只复习，关闭「回合背词」则完全暂停。当天任务完成后自动停止弹卡。
- 点击词书名称切换词书。可搜索、逐行勾选，或用「顺选」「随机」补足今天的名额。「已选」展示跨词书的待学队列，可点选取消。
- 在「选词」页按 Ctrl+V 或点「粘贴优先词」，**每行一个单词或短语**。忽略大小写、空行和多余空白，预览后点「加入优先词」。重复、已学和未收录的项目不会加入。可直接复制下面三行。

```text
apple
take off
in spite of
```

- 「选词」和「已学」右侧直接显示当前单词和释义，点击释义区可查看全文。「已学」还显示下次复习日期，点击「标记熟知」可暂停复习该词，之后可恢复。
- 「统计」按天显示首次反馈，或切换至「复习 / 新学」。鼠标悬停可看当天明细，灰色是今日未学或未来到期数量。时长累计从显示单词到提交反馈的用时。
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

`workshop` 是官方上传器工作目录，包含 `config.json`、`image.jpg` 和仅含成品 JAR 的 `content`。默认可见性为 `private`。需要公开时修改配置中的 `visibility` 为 `public`。在 Steam 登录后，从游戏安装目录的 PowerShell 执行以下命令，替换成实际工作目录。

```powershell
.\jre\bin\java.exe "-Dfile.encoding=UTF-8" -jar .\mod-uploader.jar upload -w "C:\Users\Noto\Desktop\project\BetterVocab\workshop"
```

首次上传后保留上传器写回的 `steamPublishedID`，更新时沿用该目录。工坊条目中将 ModTheSpire 和 BaseMod 设为必需物品。
