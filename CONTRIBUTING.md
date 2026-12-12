# 参与开发

这个项目最需要人帮忙的地方是**适配更多学校**。代码很小，加一所学校通常只需要改一个文件。

## 先跑起来

需要 JDK 17（AGP 8.7 不认更高版本）、Android SDK（platform 35、build-tools 36.0.0）。

```
git clone <this repo>
cd assistantkit
# 让 Android Studio 打开工程，或手动建 local.properties 写 sdk.dir
gradle assembleDebug
```

`local.properties` 不要提交。调试签名 `debug.keystore` 也一样：文件不存在时，构建脚本会用 JDK 自带的 `keytool` 自动生成一个（storepass / keypass 都是 `android`），所以第一次构建不会因为缺签名失败。

工程路径如果含中文，需要在 `gradle.properties` 里保留 `android.overridePathCheck=true`，否则 Gradle 会拒绝。

## 加一所学校的适配

先判断对方用的是什么系统。打开它的教务登录页，看页面底部有没有「正方软件」「强智科技」「青果」这类厂商标识——这是最快也最可靠的判断方式。

正方 V9（改动最小，多数学校是这类）

打开 `app/src/main/java/com/example/assistantkit/data/JwxtImport.kt`：

`SWUPL_LOGIN` 换成对方学校教务入口的完整地址，或只写域名（`Jwxt.loginUrl()` 会补 `/jwglxt/xtgl/login_slogin.html`）。

`KB_PATH` 是课表接口路径，正方一般是 `/jwglxt/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151`，参数 `xnm` 学年、`xqm` 学期（3 第一学期 / 12 第二学期 / 16 短学期）、`kzlx=ck`。

`parse()` 里按字段名取值：`kcmc` 课程名、`cdmc` 教室、`xm` 教师、`xqj` 星期（1–7）、`jc` 节次（如 `1-2`）、`zcd` 周次（如 `1-16周(单)`）。字段名不一样的学校，改这一段就够；拿不到数据时应用会把接口返回原文显示出来，照着改最省事。

非正方系统

强智、青果、URP 的接口与字段完全不同，需要另写一个解析器：请求你自己的接口，把结果映射成 `Lesson(name, day, s1, s2, weeks, teacher, room)`，其余部分（网格渲染、周次过滤、调课、今天页）全部复用，不需要动界面。

作息时间

每所学校节次与钟点不同。用户可以在「设置 → 学校适配 → 其他学校」里自己填第一节开始时间、每节分钟、课间分钟、节数；如果要给某所学校做预设，改 `assets/board.json` 里的 `periods` 数组即可。

## 界面改动

底栏项目由 `MainActivity` 里的 `screens()` 列表决定，下面 `when (id)` 里对应渲染页面。加一个分区要同时改这两处，否则底栏会多出一个点不动的按钮。

配色在 `ui/Theme.kt`：`Pal` 是界面色，`LessonPalette` 是课程色（八色相各一深一浅共十六色，课名排序后按序取色）。账本分类色在 `data/LedgerCats.kt`。

## 提交之前

不要在提交里带 API Key、学号、真实课表、`local.properties`、签名文件。`assets/board.json` 应该是空白模板，只保留作息。

界面上要保留「AI 生成」标识与使用须知，这两处不是装饰：模型输出需要标识，使用须知是给别人看的边界。

## 提 PR

说清改了哪所学校、教务系统是哪家厂商、验证到什么程度（能不能登录、能不能读到课表、有没有覆盖单双周）。适配类的 PR 最好附一张脱敏后的课表截图。

不要为了适配某所学校而破坏别校：把差异收敛在数据与解析层，界面和交互保持一套。
