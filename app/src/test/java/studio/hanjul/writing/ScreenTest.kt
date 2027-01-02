package studio.hanjul.writing

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[35],qualifiers="ru-rRU-w360dp-h800dp-xhdpi")
class ScreenTest {
    @Test fun bottomCapsuleDuringPress(){
        val practice=ui.onNode(hasText("Практика") and isSelectable())
        fun inspect(inside:Boolean){
            val bounds=practice.fetchSemanticsNode().boundsInWindow
            ui.runOnIdle{
                val root=ui.activity.window.decorView
                val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
                try {
                    root.draw(Canvas(bitmap))
                    val middle=bounds.center.y.toInt()
                    val base=bitmap.getPixel(2,middle)
                    val x=bounds.left.toInt()
                    // Probe inside the tab target and outside the rounded capsule.
                    for(px in listOf(x+4,bounds.right.toInt()-5)){
                        for(py in listOf(bounds.top.toInt()+5,bounds.bottom.toInt()-6)){
                            check(bitmap.getPixel(px,py)==base){"Unexpected tab corner at $px $py"}
                        }
                    }
                    check((bitmap.getPixel(x+bounds.width.toInt()/4,middle)!=base)==inside){
                        "Expected rounded press or selection = $inside, bounds $bounds"
                    }
                } finally {bitmap.recycle()}
            }
        }
        for(dark in listOf(false,true)){
            ui.runOnIdle{studio().appearance(dark);studio().tab=0}
            ui.waitForIdle()
            practice.assertIsNotSelected()
            inspect(false)
            practice.performTouchInput { down(center) }
            ui.mainClock.advanceTimeBy(180)
            inspect(true)
            capture(if(dark)"coal-pressed" else "paper-pressed")
            practice.performTouchInput { up() }
            practice.assertIsSelected()
            inspect(true)
            practice.performTouchInput { down(center) }
            ui.mainClock.advanceTimeBy(180)
            inspect(true)
            practice.performTouchInput { cancel() }
            practice.assertIsSelected()
            inspect(true)
        }
    }
    @Test fun motionSettingAndFastTabs(){
        ui.onNodeWithContentDescription("Настройки").performClick()
        click("Уменьшить анимацию")
        ui.runOnIdle{check(Studio(ui.activity.application).reduceMotion)}
        ui.onNodeWithText("Готово").performClick()
        for(reduced in listOf(true,false)){
            ui.runOnIdle{studio().setMotionReduced(reduced)}
            ui.waitForIdle()
            ui.mainClock.autoAdvance=false
            try {
                for(label in listOf("Прогресс","Сегодня","Практика","Сегодня","Практика")){
                    ui.onNodeWithText(label).performClick()
                    ui.mainClock.advanceTimeBy(32)
                    ui.onNode(hasText(label) and isSelectable()).assertIsSelected()
                }
            }finally{ui.mainClock.autoAdvance=true}
            ui.onNodeWithText("Уроки").assertExists()
        }
        ui.runOnIdle{check(!Studio(ui.activity.application).reduceMotion)}
    }
    @Test fun paperAppearance(){
        ui.runOnIdle{studio().rename("Жасур")}
        capture("paper-home")
        ui.onNodeWithContentDescription("Настройки").performClick()
        click("Тёплый уголь")
        click("L")
        capture("coal-settings")
        ui.runOnIdle {
            val restored=Studio(ui.activity.application)
            check(restored.darkPaper && restored.writingSize==22)
        }
        ui.onNodeWithText("Готово").performClick()
        capture("coal-home")
        ui.onNodeWithText("История").performClick()
        click("Вся тетрадь")
        ui.onNodeWithText("Тетрадь").assertExists()
        ui.onNodeWithText("Сегодня").performClick()
        ui.onNodeWithContentDescription("Создать работу").assertDoesNotExist()
        ui.onNodeWithText("Практика").performClick()
        click("Написать текст")
        ui.onNodeWithText("Свободное письмо").performClick()
        ui.onNodeWithContentDescription("Ответ").performTextInput("새로운 글을 쓴다.")
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithText("Сегодня").performClick()
        ui.onNodeWithContentDescription("Настройки").performClick()
        click("Кремовая бумага")
        ui.onNodeWithText("Готово").performClick()
        click("Продолжить")
        ui.runOnIdle{check(studio().current!!.text=="새로운 글을 쓴다." && !studio().darkPaper)}
    }
    @Test fun coalScreens(){
        ui.runOnIdle{studio().appearance(true)}
        ui.onNodeWithText("Практика").performClick()
        capture("coal-practice")
        ui.onNodeWithText("Прогресс").performClick()
        capture("coal-progress")
        ui.runOnIdle{studio().start(Mode.ESSAY,0)}
        capture("coal-essay")
        ui.onNodeWithText("Текст").performClick()
        ui.onNodeWithContentDescription("Ответ").performTextInput("스마트폰을 활용하면 모르는 단어를 바로 찾아볼 수 있다. 그러나 공부하는 동안 알림이 자주 울리면 집중력이 떨어질 수 있다.")
        capture("coal-writing")
    }
    @Test fun evidenceGuards(){
        val w=Work("q",Mode.ESSAY,first="공부를 한다.",text="공부를 한다.")
        fun reject(j:org.json.JSONObject){
            check(runCatching{checkedReview(j.toString(),w,w.text,null)}.exceptionOrNull() is CoachFailure)
        }
        reject(essayJson().put("scores",org.json.JSONArray("[12,10,24]")))
        reject(essayJson().put("reasons",org.json.JSONArray(listOf("Ошибка","Ошибка","Ошибка"))))
        val duplicate=essayJson()
        duplicate.getJSONArray("notes").apply{put(getJSONObject(0))}
        reject(duplicate)
        val identical=essayJson()
        identical.getJSONArray("notes").getJSONObject(0).put("correction",java.text.Normalizer.normalize(w.text,java.text.Normalizer.Form.NFD))
        reject(identical)
        check(checkedReview(essayJson().toString(),w,w.text,null).isNotBlank())
    }
    @Test fun disputedNote(){
        val w=Work("claim",Mode.ESSAY,first="공부를 한다.",text="공부를 한다.",day=10,aiFirst=essayJson().toString().let{validatedReview(it,Work("x",Mode.ESSAY),"공부를 한다.",null)})
        ui.runOnIdle{studio().save(w);studio().open(w.id)}
        click("Не учитывать в плане")
        ui.runOnIdle{
            val saved=Studio(ui.activity.application).progress.all.single()
            check(saved.ignores(0) && saved.firstReview()!!.notes.size==1 && saved.learningReview()!!.notes.isEmpty())
            check(studio().coach.due.isEmpty() && studio().coach.focus==null)
        }
        click("Вернуть замечание")
        ui.runOnIdle{check(studio().coach.due.single().skill==Skill.CLARITY)}
    }
    @Test fun compareScores(){
        val w=Work("two",Mode.ESSAY,first="공부를 한다.",text="집에서 공부를 한다.",reviewedText="집에서 공부를 한다.",day=10)
        val first=w.copy(aiFirst=validatedReview(essayJson().toString(),w,w.first!!,null))
        val j=essayJson().put("scores",org.json.JSONArray("[7,6,12]")).put("changes",org.json.JSONArray(listOf("Уточнено место действия.")))
        val revision=validatedReview(j.toString(),first,w.text,first.firstReview())
        ui.runOnIdle{studio().save(first.copy(aiRevision=revision));studio().open(w.id)}
        ui.onNodeWithText("Баллы до и после").performScrollTo()
        ui.onNodeWithText("10 → 12 / 26").performScrollTo()
        capture("scores13")
    }
    @Test fun repeatedPages(){
        val text="대중교통을 이용하면 도로 위의 자동차 수를 줄일 수 있다."
        val j=org.json.JSONObject(scanRaw(text,"ok"))
        j.getJSONArray("pages").put(org.json.JSONObject().put("page",2).put("state","ok").put("text",text.replace(" ","")))
        check(runCatching{parsePages(j.toString(),2)}.exceptionOrNull() is CoachFailure)
        check(runCatching{parsePages(scanRaw("도□","ok"),1)}.exceptionOrNull() is CoachFailure)
        check(parsePages(scanRaw("도□","unclear"),1).single()=="도□")
    }
    private fun fresh(){
        ui.runOnIdle{
            val app=ui.activity.application
            app.getSharedPreferences("writing_v1",0).edit().clear().commit()
            check(Studio(app).welcome)
            studio().showWelcome()
        }
    }
    @Test fun firstOfflineStart(){
        fresh()
        capture("welcome12")
        ui.onNodeWithText("Давай начнём").performClick()
        click("Уроки по порядку")
        capture("choose-route")
        ui.onNodeWithText("Дальше").performClick()
        click("2")
        capture("choose-goal")
        ui.onNodeWithText("Сохранить план").performClick()
        ui.runOnIdle{
            val restored=Studio(ui.activity.application)
            check(restored.training=="guided" && restored.goal==2)
        }
        click("Начать")
        ui.onNodeWithText("Урок 01").assertExists()
        ui.runOnIdle{
            check(!Studio(ui.activity.application).welcome)
            check(studio().busy==null && !studio().keyReady)
        }
    }
    @Test fun introDiagnosis(){
        fresh()
        ui.onNodeWithText("Давай начнём").performClick()
        click("30 дней")
        ui.onNodeWithText("Дальше").performClick()
        ui.onNodeWithText("Назад").performClick()
        ui.onNodeWithText("30 дней").assertIsSelected()
        ui.onNodeWithText("Дальше").performClick()
        ui.onNodeWithText("Сохранить план").performClick()
        ui.runOnIdle{check(studio().current==null && studio().training=="intensive")}
        click("Начать")
        click("Начать · 30 мин")
        ui.runOnIdle{
            val w=studio().current!!
            check(w.timed && w.mode==Mode.ESSAY && w.index==diagnosticIndex && w.deadline>studio().now)
        }
    }
    @Test fun upgradeAndPreferences(){
        val vm=studio()
        ui.runOnIdle{
            vm.importText("학교에 간다.")
            vm.back()
            val app=ui.activity.application
            app.getSharedPreferences("writing_v1",0).edit().remove("introduced").commit()
            val migrated=Studio(app)
            check(!migrated.welcome && migrated.progress.draft!!.text=="학교에 간다.")
        }
        ui.onNodeWithContentDescription("Настройки").performClick()
        capture("settings12")
        click("30 дней")
        click("3")
        ui.onNodeWithText("Готово").performClick()
        ui.runOnIdle{
            val restored=Studio(ui.activity.application)
            check(restored.training=="intensive" && restored.goal==3 && restored.progress.draft!!.text=="학교에 간다.")
        }
    }
    @Test @Config(qualifiers="ru-rRU-w320dp-h640dp-xhdpi") fun compactIntro(){
        ui.runOnIdle{org.robolectric.RuntimeEnvironment.setFontScale(1.3f)}
        try{
            fresh()
            ui.onNodeWithText("Пропустить").performClick()
            ui.onNodeWithContentDescription("Настройки").performClick()
            click("Как начать")
            ui.onNodeWithText("Назад").performClick()
            ui.onNodeWithText("Готово").performClick()
            ui.onNodeWithText("План на сегодня").assertExists()
        }finally{ui.runOnIdle{org.robolectric.RuntimeEnvironment.setFontScale(1f)}}
    }
    @Test fun removeKeyConfirmation(){
        ui.runOnIdle{
            val app=ui.activity.application
            app.getSharedPreferences("gemini_vault",0).edit().putString("cipher","test-only").commit()
            check(Studio(app).keyReady)
        }
        ui.runOnIdle{ui.activity.viewModelStore.clear()}
        ui.activityRule.scenario.recreate()
        ui.onNodeWithContentDescription("Настройки").performClick()
        click("Gemini")
        click("Удалить ключ")
        ui.onNodeWithText("Отмена").performClick()
        ui.runOnIdle{check(studio().keyReady)}
        click("Удалить ключ")
        ui.onNodeWithText("Удалить").performClick()
        ui.runOnIdle{check(!Studio(ui.activity.application).keyReady)}
    }
    @Test @Config(qualifiers="ru-rRU-w320dp-h640dp-xhdpi") fun essayDesk(){
        ui.runOnIdle{studio().start(Mode.ESSAY,1)}
        capture("essayPrompt")
        ui.onNodeWithText("План").performClick()
        ui.onNodeWithContentDescription("Заметки к эссе").performTextInput("근거와 예시")
        ui.onNodeWithText("К тексту").performClick()
        ui.onNodeWithContentDescription("Ответ").performTextInput("대중교통을 이용한다.")
        ui.onNodeWithText("Задание").performClick()
        click(topics[1].tasks.first())
        ui.onNodeWithContentDescription("Ответ").assertTextContains("대중교통을 이용한다.")
        capture("essayWriting")
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.runOnIdle{
            val saved=Studio(ui.activity.application).progress.draft!!
            check(saved.plan=="근거와 예시" && saved.text=="대중교통을 이용한다.")
            studio().open(saved.id)
        }
        ui.onNodeWithText("К самопроверке").performClick()
        ui.runOnIdle{check(studio().current!!.first=="대중교통을 이용한다.")}
    }
    @Test fun photoForTopic(){
        ui.runOnIdle{studio().pickedTopic=2;studio().sheet=Sheet.TIMER}
        click("Загрузить фото по этой теме")
        ui.onNodeWithText("Листы по порядку").assertExists()
        ui.runOnIdle{check(studio().current!!.index==2 && studio().current!!.first==null)}
    }
    @Test fun botanicalNavigation(){
        ui.runOnIdle {studio().rename("Жасур")}
        ui.onNodeWithText("Привет, Жасур").assertExists()
        ui.onNodeWithText("Практика").performClick()
        ui.onNodeWithText("Слова для эссе").assertExists()
        ui.onNodeWithText("Прогресс").performClick()
        ui.onNodeWithText("Мои ошибки").assertExists()
        capture("new-progress")
        click("Мои ошибки")
        ui.onNodeWithText("Здесь появятся фрагменты проверенных работ.").assertExists()
        ui.onNodeWithText("Сегодня").performClick()
        ui.onNodeWithText("План на сегодня").assertExists()
    }
    @Test fun finalExam() {
        ui.onNodeWithText("Практика").performClick()
        click("Уроки")
        click("12  Экзаменационная практика")
        click("96   Финальная проба №54")
        click("Запустить таймер")
        ui.onNodeWithText("Урок 96").assertExists()
        ui.onNodeWithText("Подсказка").assertDoesNotExist()
        capture("exam96")
    }
    @Test fun migrate() {
        ui.runOnIdle {
            val app=ui.activity.application
            val prefs=app.getSharedPreferences("writing_v1",0)
            prefs.edit().putString("entry:old","""{"id":"old","mode":"COURSE","index":2,"text":"좋아진다."}""").commit()
            val w=Studio(app).progress.draft!!
            org.junit.Assert.assertEquals("Смени стиль",w.title)
            org.junit.Assert.assertEquals(16,w.index)
            org.junit.Assert.assertEquals("좋아진다.",w.text)
            prefs.edit().remove("entry:old").commit()
        }
    }
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    @org.junit.Before fun startEmpty(){
        ui.runOnIdle {
            val model = androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
            model.closeWelcome()
            model.flush()
            model.progress.all.forEach { model.discard(it) }
            model.daily(1)
            model.track("guided")
            model.tab=0
            model.back()
            check(model.progress.home == HomeState.FIRST)
        }
        ui.waitForIdle()
    }
    private fun capture(label:String){
        val dir=System.getProperty("screenDir") ?: return
        ui.waitForIdle()
        ui.runOnIdle {
            val root=ui.activity.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            File(dir).mkdirs()
            File(dir,label+".png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            bitmap.recycle()
        }
    }
    private fun click(s:String){ui.onNodeWithText(s).performScrollTo().performClick()}
    @Test fun firstLesson() {
        capture("home")
        ui.onNodeWithText("План на сегодня").performScrollTo()
        capture("stats")
        click("Начать")
        ui.onNodeWithText("К письму").performClick()
        val text="스마트폰은 공부에 도움이 된다."
        ui.onNodeWithContentDescription("Ответ").performTextInput(text)
        capture("edit")
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithText("Продолжить").performScrollTo().assertIsDisplayed()
        capture("draft")
        click("Продолжить")
        ui.onNodeWithText("К самопроверке").performClick()
        capture("review")
        ui.onNodeWithText("Сохранить работу").performClick()
        ui.onNodeWithText("Сохранено",substring=true).assertExists()
        click("На главную")
        ui.onNodeWithText("Цель выполнена").assertExists()
        capture("done")
        ui.onNodeWithText("Прогресс").performClick()
        click("Тетрадь")
        ui.onNodeWithText("Завершено · 1").assertExists()
    }
    @Test fun goalsAndRoutes() {
        ui.onNodeWithContentDescription("Настройки").performClick()
        ui.onNode(hasText("2") and !hasContentDescription("работ:",substring=true)).performClick()
        ui.onNodeWithText("Готово").performClick()
        capture("peach")
        ui.onNodeWithText("Практика").performClick()
        click("Уроки")
        capture("course")
        ui.onNodeWithText("Практика").performClick()
        click("Написать текст")
        click("Городской транспорт")
        click("Начать эссе")
        ui.onNodeWithText("Эссе · 쓰기 54").assertExists()
        capture("essay")
    }
    @Test fun helpAndGoal() {
        ui.onNodeWithContentDescription("Настройки").performClick()
        ui.onNode(hasText("1") and !hasContentDescription("работ:",substring=true)).performClick()
        ui.onNodeWithText("Готово").performClick()
        capture("blue")
        ui.onNodeWithText("Практика").performClick()
        click("Уроки")
        click("06   Объясни причину")
        ui.onNodeWithText("К письму").performClick()
        click("Подсказка")
        click("Показать слова")
        click("Показать начало")
        click("Попробовать самому")
        ui.onNodeWithContentDescription("Ответ").performTextInput("알림이 자주 울리면 집중하기 어렵다.")
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithText("Сегодня").performClick()
        capture("six")
        ui.onNodeWithText("Продолжить").assertExists()
    }
    @Test fun restoreAndDelete(){
        click("Начать")
        ui.onNodeWithText("К письму").performClick()
        val text="스마트폰으로 공부한다."
        ui.onNodeWithContentDescription("Ответ").performTextInput(text)
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.runOnIdle {
            val restored=Studio(ui.activity.application)
            org.junit.Assert.assertEquals(text,restored.progress.draft?.text)
        }
        click("Продолжить")
        ui.onNodeWithContentDescription("Удалить").performClick()
        click("Удалить")
        ui.onNodeWithText("Начать").assertExists()
    }
    @Test @Config(qualifiers="ru-rRU-w320dp-h640dp-xhdpi") fun small(){
        capture("small")
        click("Начать")
        ui.onNodeWithText("К письму").performClick()
        ui.onNodeWithText("К самопроверке").assertIsNotEnabled()
    }

    @Test fun warmupRetry(){
        click("Начать")
        capture("warm")
        click("사전은 책상 위에 있다.")
        ui.onNodeWithText("Проверить").performClick()
        ui.onNodeWithText("Попробуй ещё раз").assertExists()
        ui.onNodeWithText("Повторить").performClick()
        click("사전으로 단어의 뜻을 확인할 수 있다.")
        ui.onNodeWithText("Проверить").performClick()
        ui.onNodeWithText("Верно!").assertExists()
        capture("correct")
        ui.onNodeWithText("Перейти к письму").performClick()
        ui.onNodeWithContentDescription("Ответ").assertExists()
    }
    @Test fun orderRestore(){
        ui.onNodeWithText("Практика").performClick()
        click("Уроки")
        click("05   Оформление абзаца")
        val d=drills.getValue(4)
        click(d.parts[0])
        ui.runOnIdle {
            val restored=Studio(ui.activity.application)
            org.junit.Assert.assertEquals("0",restored.progress.draft?.picks)
            check(restored.progress.course.isEmpty())
        }
        click(d.parts[2])
        click(d.parts[2])
        click(d.parts[1])
        click(d.parts[2])
        capture("sequence")
        ui.onNodeWithText("Проверить").performClick()
        ui.onNodeWithText("Верно!").assertExists()
    }

    @Test fun gapAndOdd(){
        for(index in listOf(5,41)){
            ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java].choose(index) }
            val d=drills.getValue(index)
            click(d.parts.first())
            ui.onNodeWithText("Проверить").performClick()
            ui.onNodeWithText("Верно!").assertExists()
            ui.onNodeWithContentDescription("Назад").performClick()
            ui.onNodeWithText("Продолжить").assertExists()
            ui.runOnIdle { check(studio().progress.draft?.index==index) }
        }
    }
    @Test fun versionTwoDraft(){
        ui.runOnIdle{
            val app=ui.activity.application
            val prefs=app.getSharedPreferences("writing_v1",0)
            prefs.edit().putString("entry:v2","""{"courseVersion":2,"id":"v2","mode":"COURSE","index":5,"text":"이유가 있다."}""").commit()
            val work=Studio(app).progress.draft!!
            check(work.writing && work.index==5 && work.text=="이유가 있다.")
            prefs.edit().remove("entry:v2").commit()
        }
    }

    private fun sampleFeedback(quote:String="공부를 한다.",applied:String="null") = """{"summary":"Тезис можно уточнить.","scores":[5,4,10],"notes":[{"skill":"CLARITY","quote":"$quote","hint":"Как уточнить?","explanation":"Назови эффект.","correction":"집중력이 높아진다.","type":"error"}],"next":"Уточни мысль.","focus":"CLARITY","challenge":"독서의 장점은 무엇인가?","cue":"Назови эффект.","applied":$applied}"""
    @Test fun coachValidation(){
        val raw=sampleFeedback()
        val data=parseFeedback(raw,"공부를 한다.",true)
        check(data.scores!!.sum()==19)
        check(runCatching{parseFeedback(raw,"다른 답이다.",true)}.isFailure)
        check(runCatching{parseFeedback(raw.replace("[5,4,10]","[13,4,10]"),"공부를 한다.",true)}.isFailure)
        check(parseTarget("""{"title":"Практика","question":"운동이 왜 필요한가?","cue":"Напиши причину.","skill":"LOGIC"}""").skill==Skill.LOGIC)
        check(chooseModel(listOf("gemini-2.5-flash","gemini-3.8-flash","gemini-4.0-flash-preview"))=="gemini-3.8-flash")
    }
    @Test fun studioRoute(){
        ui.runOnIdle{androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java].track("adaptive")}
        ui.onNodeWithText("Hanjul54").assertExists()
        capture("studio")
        ui.onNodeWithText("Практика").performClick()
        click("Пробное эссе · 30 минут")
        ui.onNodeWithText("Эссе · 쓰기 54").assertExists()
        ui.runOnIdle {
            val vm=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
            val w=vm.current!!
            vm.save(w.copy(text="공부를 한다.",first="공부를 한다.",deadline=0,aiFirst=sampleFeedback()))
        }
        ui.onNodeWithText("Разбор письма").assertExists()
        ui.onNodeWithText("Разбор письма").performScrollTo()
        click("Объяснение")
        ui.onNodeWithText("Назови эффект.").assertExists()
        capture("coachReview")
        ui.onNodeWithText("Сохранить работу").performClick()
        click("Применить навык на новой теме")
        ui.onNodeWithText("독서의 장점은 무엇인가?").assertExists()
        ui.runOnIdle {
            val vm=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
            check(vm.current?.mode==Mode.TARGET)
            check(vm.coach.evidence[Skill.CLARITY]==1)
            val restored=Studio(ui.activity.application)
            check(restored.progress.all.any{it.aiFirst.isNotBlank()})
        }
    }
    @Test fun personalRoute(){
        ui.runOnIdle{
            val vm=studio()
            val t="공부를 한다."
            vm.save(Work("source",Mode.ESSAY,text=t,first=t,day=vm.today-1,aiFirst=sampleFeedback()))
            vm.tab=6
        }
        ui.onNodeWithText("Пора повторить на новой теме · шаг 1 из 4").assertExists()
        capture("route11")
        click("За 30 дней")
        click("Все навыки · 8")
        click("Как объяснить своё мнение")
        ui.onNodeWithText("Встроенный урок").assertExists()
        ui.runOnIdle{studio().sheet=null}
        click("Открыть задание")
        click("Повторить на новой теме")
        ui.runOnIdle{
            val w=studio().current!!
            check(w.targetSkill=="CLARITY" && w.parent=="source" && w.mode==Mode.TARGET)
            check(w.question.isNotBlank() && !w.assistance)
        }
    }
    @Test fun coachingSchedule(){
        val origin=Work("o",Mode.ESSAY,text="공부를 한다.",first="공부를 한다.",day=10,aiFirst=sampleFeedback())
        check(coaching(listOf(origin),11).due.single().nextDay==11L)
        val applied=sampleFeedback(applied="true")
        val clean=org.json.JSONObject(applied).put("notes",org.json.JSONArray()).toString()
        val retry=Work("t",Mode.TARGET,text="공부를 한다.",first="공부를 한다.",day=11,parent="o",targetSkill="CLARITY",aiFirst=clean)
        check(coaching(listOf(origin,retry),11).due.single().nextDay==14L)
        check(coaching(listOf(origin,retry.copy(day=10)),11).due.single().nextDay==11L)
    }

    @Test fun importTextFromOldApp(){
        ui.runOnIdle {
            val vm=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
            vm.importText("한국어를 공부한다.")
            check(vm.current!!.mode==Mode.FREE)
            check(Studio(ui.activity.application).progress.draft!!.text=="한국어를 공부한다.")
        }
        ui.onNodeWithContentDescription("Ответ").assertExists()
    }
    private fun essayJson():org.json.JSONObject{
        val item=org.json.JSONObject().put("state","partial").put("quote","공부를 한다.").put("why","Нужен пример.")
        val missing=org.json.JSONObject().put("state","missing").put("quote","").put("why","Добавь ответ.")
        return org.json.JSONObject(sampleFeedback()).put("proof","").put("changes",org.json.JSONArray())
            .put("coverage",org.json.JSONArray().put(item).put(missing).put(missing))
            .put("reasons",org.json.JSONArray(listOf("Один пункт.","Нет вывода.","Простые фразы.")))
    }
    @Test fun detailedEssay(){
        val w=Work("audit",Mode.ESSAY,text="공부를 한다.",first="공부를 한다.",day=10)
        val raw=validatedReview(essayJson().toString(),w,w.text,null)
        val f=w.copy(aiFirst=raw).firstReview()!!
        check(f.audit!!.coverage.size==3)
        check(reviewPrompt(w,"공부를 많이 한다.",f).contains("공부를 한다."))
        check(runCatching{validatedReview(raw,w,w.text,f)}.isFailure)
        check(runCatching{validatedReview(raw.replace("공부를","여행을"),w,w.text,null)}.isFailure)
        check(runCatching{validatedReview(raw.replace("[5,4,10]","[5.8,4,10]"),w,w.text,null)}.isFailure)
        ui.runOnIdle{
            val vm=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
            vm.track("adaptive");vm.save(w.copy(aiFirst=raw));vm.open(w.id)
        }
        click("Почему такие баллы?")
        ui.onNodeWithText("Один пункт.").assertExists()
        ui.onNodeWithText("Три вопроса задания").performScrollTo()
        capture("audit5")
        click("Исключить разбор из карты")
        ui.runOnIdle{
            val vm=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
            check(vm.coach.reviews==0 && Studio(ui.activity.application).coach.reviews==0)
        }
        click("Вернуть разбор в карту")
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithText("Прогресс").performClick()
        click("Открыть задание")
        ui.onNodeWithText("Из твоей работы").assertExists()
        capture("skill5")
    }
    @Test fun repeatedEvidence(){
        val json=org.json.JSONObject(sampleFeedback())
        json.getJSONArray("notes").put(org.json.JSONObject(json.getJSONArray("notes").getJSONObject(0).toString()).put("quote","한다."))
        val o=Work("one",Mode.ESSAY,text="공부를 한다.",first="공부를 한다.",day=10,time=1,aiFirst=json.toString())
        val c=coaching(listOf(o,o.copy(id="two",day=11,time=2)),12)
        check(c.evidence[Skill.CLARITY]==2 && c.due.size==1)
        val clean=json.put("notes",org.json.JSONArray()).put("applied",true).toString()
        val list=mutableListOf(o)
        for((i,d) in listOf(11L,14L,21L,35L).withIndex()){
            list.add(o.copy(id="task$i",mode=Mode.TARGET,targetSkill="CLARITY",targetQuestion="주제$i",day=d,time=d,aiFirst=clean))
            check(coaching(list,d).stages[Skill.CLARITY]==i+1)
        }
        check(coaching(list,35).due.isEmpty())
        check(coaching(list,35).focus==null)
        check(coaching(list.dropLast(1)+list.last().copy(targetQuestion="주제0"),35).stages[Skill.CLARITY]==3)
        check(coaching(list.dropLast(1)+list.last().copy(hints=1),35).stages[Skill.CLARITY]==3)
    }
    @Test fun proofAndSchema(){
        val w=Work("a",Mode.TARGET,targetSkill="LOGIC",targetQuestion="도서관의 장점은?",first="공부를 한다.")
        val shape=responseShape(w).getJSONObject("properties")
        check(shape.has("proof") && !shape.has("scores"))
        check(responseShape(w.copy(mode=Mode.ESSAY)).getJSONObject("properties").has("coverage"))
        check(!responseShape(null).has("notes"))
        val j=org.json.JSONObject(sampleFeedback()).put("applied",true).put("proof","없는 문장")
        check(runCatching{validatedReview(j.toString(),w,w.first!!,null)}.isFailure)
        j.put("proof",w.first)
        val raw=validatedReview(j.toString(),w,w.first!!,null)
        val f=w.copy(aiFirst=raw).firstReview()!!
        check(f.scores==null && f.applied==true)
        check(responseShape(w,f).getJSONObject("properties").has("changes"))
        j.put("changes",org.json.JSONArray(listOf("Исправлено.")))
        check(validatedReview(j.toString(),w,w.first!!,f).isNotBlank())
    }
    @Test fun studyWord(){
        ui.onNodeWithText("Практика").performClick()
        click("Слова для эссе")
        ui.waitUntil(10000){ui.onAllNodesWithText("Начать практику").fetchSemanticsNodes().isNotEmpty()}
        capture("words6")
        ui.onNodeWithText("Начать практику").performClick()
        capture("phrase6")
        ui.onNodeWithText("☆ Сохранить").performClick()
        click("Скрыть и вспомнить")
        ui.onNodeWithText("근거를 제시하다").assertDoesNotExist()
        ui.onNodeWithContentDescription("Выражение").performTextInput("근거를 제시하다")
        click("Сверить с карточкой")
        ui.onNodeWithText("Точно").assertExists()
        ui.runOnIdle{
            val model=Studio(ui.activity.application)
            check("근거를 제시하다" in model.words.favorites)
            check(model.words.records["근거를 제시하다"]!!.due==model.today+1)
        }
        click("Написать свою фразу")
        ui.onNodeWithContentDescription("Ответ").performTextInput("필자는 근거를 제시한다.")
        ui.runOnIdle{
            val w=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java].current!!
            check(w.parent=="lex:근거를 제시하다" && reviewPrompt(w,w.text,null).contains("requiredExpression"))
        }
    }
    @Test fun personalLexicon(){
        val source="필자는 근거를 제시한다."
        val j=essayJson().put("format",5)
        j.getJSONArray("notes").getJSONObject(0).put("skill","WORDS").put("quote",source).put("correction","스트레스를 해소한다.")
        j.getJSONArray("coverage").getJSONObject(0).put("quote",source)
        val usage=org.json.JSONObject().put("ko","근거를 제시하다").put("quote",source)
        j.put("uses",org.json.JSONArray().put(usage))
        val w=Work("essay6",Mode.ESSAY,text=source,first=source,aiFirst=j.toString(),day=1)
        val data=wordHistory(listOf(w))
        check("스트레스를 해소하다" in data.errors)
        check(data.uses["근거를 제시하다"]!!.verified)
        check(wordHistory(listOf(w.copy(excluded=true))).uses.isEmpty())
        check(wordHistory(listOf(w.copy(hints=1))).uses.isEmpty())
        usage.put("quote","없는 문장")
        check(parseUsage(j,source).isEmpty())
        check(!wordHistory(listOf(w.copy(aiFirst=""))).uses.values.single().verified)
    }
    @Test fun independentTransfer(){
        val ko="스트레스를 해소하다"
        val phrase=bank.first{it.ko==ko}
        val j=essayJson().put("format",5)
        val original="스트레스를 해결한다."
        j.getJSONArray("notes").getJSONObject(0).put("skill","WORDS").put("correction","스트레스를 해소한다.")
            .put("quote",original).put("explanation","Когда речь о снятии стресса, естественнее глагол 해소하다.")
        j.getJSONArray("coverage").getJSONObject(0).put("quote",original)
        val origin=Work("origin",Mode.ESSAY,text=original,first=original,aiFirst=j.toString(),day=1,time=10)
        val text="학생들은 운동을 통해 스트레스를 해소한다."
        val later=Work("later",Mode.ESSAY,index=1,text=text,first=text,day=2,time=20)
        fun match(w:Work)=wordHistory(listOf(origin,w)).transfers[ko]
        check(match(later)?.verified==false)
        listOf(later.copy(time=9),later.copy(index=0),later.copy(hints=1),later.copy(day=null),
            later.copy(excluded=true),later.copy(first="운동을 한다.")).forEach{check(match(it)==null)}
        check(wordHistory(listOf(origin.copy(ignoredNotes=1),later)).transfers.isEmpty())
        check(wordHistory(listOf(origin,later,origin.copy(id="again",time=30))).transfers.isEmpty())
        val second=essayJson().put("format",5)
        second.getJSONArray("notes").getJSONObject(0).put("quote",text).put("skill","LOGIC")
        second.getJSONArray("coverage").getJSONObject(0).put("quote",text)
        second.put("uses",org.json.JSONArray().put(org.json.JSONObject().put("ko",ko).put("quote",text)))
        check(match(later.copy(aiFirst=second.toString()))?.verified==true)
        ui.runOnIdle{
            val vm=studio()
            vm.save(origin);vm.save(later);vm.tab=4;vm.words.open(phrase)
        }
        ui.waitUntil(10000){ui.onAllNodesWithText("После ошибки").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("Открыть эссе").performScrollTo()
        capture("words14")
        click("Открыть эссе")
        ui.runOnIdle{check(studio().current?.id=="later")}
    }
    @Test fun variedRecall(){
        val v=bank.first()
        check((0..2).map{phraseTask(v,it).question}.distinct().size==3)
        ui.runOnIdle{
            val vm=studio()
            vm.writePhrase(v)
            val id=vm.current!!.id
            vm.back();vm.writePhrase(v)
            check(vm.current!!.id==id)
        }
    }
    @Test fun clozeRecall(){
        ui.runOnIdle{
            val vm=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
            vm.words.record(bank.first(),vm.today-1,true)
            vm.words.open(bank.first(),true)
            vm.tab=4
        }
        ui.waitUntil(10000){ui.onAllNodesWithContentDescription("Выражение").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("근거를 제시하다").assertDoesNotExist()
        capture("cloze6")
        ui.onNodeWithContentDescription("Выражение").performTextInput("근거를 제시한다.")
        click("Сверить с карточкой")
        ui.onNodeWithText("Точно").assertExists()
        ui.runOnIdle{
            val vm=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
            check(vm.words.records[bank.first().ko]!!.due==vm.today+3)
        }
    }
    private fun studio()=androidx.lifecycle.ViewModelProvider(ui.activity)[Studio::class.java]
    @Test fun intensiveSeven(){
        ui.runOnIdle{studio().track("intensive");studio().tab=5}
        ui.onNodeWithText("День 1 из 30").assertExists()
        ui.onNodeWithText("Пробное эссе · 30 минут").assertDoesNotExist()
        capture("intensive7")
        click("Начать · 30 мин")
        ui.runOnIdle{
            val vm=studio()
            val w=vm.current!!
            check(w.index==diagnosticIndex && w.timed && w.deadline>0)
            vm.edit("운동은 건강에 좋다.")
            vm.review()
            vm.finish()
            vm.back()
        }
        ui.onNodeWithText("День 2 из 30").assertExists()
        click("Все дни")
        ui.onNodeWithContentDescription("День 30, только просмотр").performScrollTo().performClick()
        ui.onNodeWithText("세대 간 소통").assertExists()
        capture("preview-day")
        ui.onNodeWithText("Начать · 30 мин").assertDoesNotExist()
        click("К текущему дню · 2")
        ui.onNodeWithText("День 2 из 30").assertExists()
        ui.runOnIdle{check(studio().current==null)}
    }
    @Test fun finalDayReview(){
        ui.runOnIdle{month.last().start(studio())}
        ui.onNodeWithText("Разобрать приём").assertDoesNotExist()
        ui.runOnIdle {
            val vm=studio()
            check(vm.current!!.index==95)
            vm.edit("서로 대화한다.")
            vm.review()
        }
        ui.onNodeWithText("Правка по уроку").assertExists()
    }
    @Test fun builderSeven(){
        ui.runOnIdle{month[4].start(studio())}
        val answers=listOf("동아리 활동은 책임감을 키워 준다.","학생마다 맡은 일이 있기 때문이다.","예를 들어 회장은 모임을 준비한다.","이처럼 학생들은 책임감을 기를 수 있다.")
        answers.forEachIndexed{i,t->
            ui.onNodeWithContentDescription("Фраза").performTextInput(t)
            if(i==1){
                ui.runOnIdle{
                    val vm=studio()
                    val id=vm.current!!.id
                    vm.back()
                    val saved=Studio(ui.activity.application).progress.all.first{it.id==id}
                    check(saved.assistance && labs[1].restore(saved.plan).lines[1]==t)
                    month[4].start(vm)
                    check(vm.current!!.id==id)
                }
            }
            if(i==2)capture("paragraph7")
            ui.onNodeWithText(if(i==3)"К самопроверке" else "Дальше").performClick()
        }
        ui.runOnIdle{
            val w=studio().current!!
            check(w.reviewing && w.first==answers.joinToString(" "))
            check(!reviewPrompt(w,w.text,null).contains("lines"))
        }
        ui.onNodeWithText("Сохранить работу").performClick()
        click("Без опоры на новой теме")
        ui.runOnIdle{
            val w=studio().current!!
            check(!w.assistance && w.labIndex()==null && w.question==labs[1].transfer)
        }
    }
    @Test fun expandSeven(){
        ui.runOnIdle{studio().recommendLab(Skill.CLARITY)}
        val result="학생들은 책을 읽으면서 새로운 표현을 접해 어휘력을 기를 수 있다."
        listOf("독서는 어휘력을 키워 준다.","독서는 학생들의 어휘력을 키워 준다.",result).forEachIndexed{i,line->
            ui.onNodeWithContentDescription("Фраза").performTextInput(line)
            if(i==1)capture("expand7")
            ui.onNodeWithText(if(i==2)"К самопроверке" else "Дальше").performClick()
        }
        ui.runOnIdle{check(studio().current!!.first==result)}
        ui.onNodeWithText("Как менялась фраза").assertExists()
    }
    @Test fun lessonSeven(){
        ui.runOnIdle{studio().choose(30)}
        ui.onNodeWithText("К письму").performClick()
        click("Разобрать приём")
        click("Сверить с примером")
        ui.onNodeWithText(techniques[30].model).assertExists()
        capture("lesson7")
        ui.runOnIdle{check(studio().current!!.assistance)}
    }
    @Test fun skippedDayDraftAndComparison(){
        val last="학생과 어른은 경험을 나눌 수 있다."
        ui.runOnIdle{
            val vm=studio()
            vm.track("intensive");vm.tab=5
            month.last().start(vm)
            vm.edit(last)
            vm.back()
        }
        click("Продолжить день 30")
        ui.runOnIdle{
            val vm=studio()
            check(vm.current!!.text==last)
            vm.review()
            vm.save(vm.current!!.copy(text="세대 간 대화가 중요하다.".repeat(50)))
            vm.finish()
            vm.back()
            month.first().start(vm)
            vm.edit("여가 생활이 필요하다.")
            vm.review()
            vm.finish()
            vm.back()
        }
        ui.onNodeWithText("День 2 из 30").assertExists()
        click("Сравнить дни 1 и 30")
        ui.onNodeWithText(last).assertExists()
        ui.onNodeWithText("여가 생활이 필요하다.").assertExists()
        ui.runOnIdle{
            val vm=studio()
            vm.discard(MonthProgress(vm.progress).work(0)!!)
        }
        ui.onNodeWithText("Сравнить дни 1 и 30").assertDoesNotExist()
        ui.onNodeWithText("День 1 из 30").assertExists()
    }
    private fun scanRaw(text:String="스마트폰은 학□에 도움이 된다.",state:String="unclear")=
        org.json.JSONObject().put("pages",org.json.JSONArray().put(org.json.JSONObject()
            .put("page",1).put("state",state).put("text",text))).toString()
    private fun exampleSheet(images:PaperImages):Page {
        // Robolectric isolates cache directories per test, FileProvider caches by authority.
        // Exercise the provider once in privateImages and use the same camera output format here.
        val token="a".repeat(32)
        val file=images.cameraFile(token)
        file.parentFile!!.mkdirs()
        val b=Bitmap.createBitmap(2240,960,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        c.drawColor(android.graphics.Color.rgb(255,253,248))
        val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color=android.graphics.Color.rgb(192,119,91);p.strokeWidth=3f
        for(y in 0..5){
            val top=80f+y*142
            c.drawLine(120f,top,2120f,top,p)
            c.drawLine(120f,top+100,2120f,top+100,p)
            for(x in 0..20)c.drawLine(120f+x*100,top,120f+x*100,top+100,p)
        }
        p.color=android.graphics.Color.rgb(30,46,75);p.textSize=76f;p.textAlign=android.graphics.Paint.Align.CENTER
        listOf(" 스마트폰은 학습에 도움이 된다.","예를 들어 모르는 단어를 바로 찾을","수 있다. 그러나 알림이 울리면 공부","에 집중하기 어려울 수 있다.").forEachIndexed{y,line->
            line.forEachIndexed{x,ch->c.drawText(ch.toString(),170f+x*100,158f+y*142,p)}
        }
        file.outputStream().use{check(b.compress(Bitmap.CompressFormat.JPEG,92,it))}
        b.recycle()
        val page=images.ingest(null,token)
        check(!file.exists())
        return page
    }
    @Test fun paperPhotoFlow(){
        ui.onNodeWithText("Практика").performClick()
        click("Написать текст")
        click("Рукописное эссе")
        capture("task8")
        ui.onNodeWithText("К снимкам").performClick()
        capture("photo8")
        val vm=ui.runOnIdle{studio()}
        val page=exampleSheet(vm.photos)
        ui.runOnIdle{
            val w=vm.current!!
            vm.updatePaper(w,w.paper!!.copy(pages=listOf(page)))
        }
        ui.waitUntil(8000){ui.onAllNodesWithContentDescription("Снимок рукописи").fetchSemanticsNodes().isNotEmpty()}
        click("Увеличить снимок")
        ui.onNodeWithText("Закрыть").performClick()
        ui.runOnIdle{
            val w=vm.current!!
            vm.acceptPages(w,scanRaw("스마트폰은 학□에 도움이 된다. 예를 들어 모르는 단어를 바로 찾을 수 있다. 그러나 알림이 울리면 공부에 집중하기 어려울 수 있다."))
            vm.review();vm.confirmPaper()
            check(vm.current!!.first==null && vm.coach.reviews==0)
        }
        ui.waitUntil(8000){ui.onAllNodesWithContentDescription("Снимок рукописи").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("Текст сверил · к разбору").assertIsNotEnabled()
        capture("check8")
        click("Найти следующий □")
        ui.onNodeWithContentDescription("Текст рукописи").performTextInput("습")
        ui.onNodeWithText("Текст сверил · к разбору").assertIsEnabled()
        ui.runOnIdle{check(vm.current!!.text.contains("학습에"))}
        ui.onNodeWithContentDescription("Текст рукописи").performTextReplacement("공부를 한다.")
        ui.onNodeWithText("Текст сверил · к разбору").performClick()
        ui.onNodeWithText("Самопроверка").assertExists()
        ui.runOnIdle{
            val w=vm.current!!
            check(w.first=="공부를 한다." && w.essayTask())
            check(!reviewPrompt(w,w.text,null).contains("학□"))
            val raw=validatedReview(essayJson().toString(),w,w.text,null)
            vm.save(w.copy(aiFirst=raw))
            vm.edit("집에서 공부를 한다.")
            vm.finish()
            vm.back()
            val copy=Studio(ui.activity.application).progress.all.single{it.id==w.id}
            check(copy.paper!!.original.single().contains("학□") && copy.first==w.text && copy.text!=w.text)
            check(copy.firstReview()!!.scores!!.sum()==19 && vm.coach.reviews==1)
            vm.discard(copy)
        }
        ui.waitUntil(8000){!vm.photos.file(page).exists()}
    }
    @Test fun photoParserAndPayload(){
        val raw=scanRaw("  제가 학교애 갔다.\n  글을 쓴다. ","ok")
        check(parsePages(raw,1).single()=="  제가 학교애 갔다.\n  글을 쓴다. ")
        check(runCatching{parsePages(raw,2)}.isFailure)
        check(runCatching{parsePages(scanRaw("공부한다."),1)}.isFailure)
        check(runCatching{parsePages(scanRaw("","retake"),1)}.exceptionOrNull() is CoachFailure)
        check(runCatching{parsePages(scanRaw("hello","ok"),1)}.isFailure)
        check(runCatching{parsePages(raw.replace("\"page\":1","\"page\":2"),1)}.isFailure)
        check(runCatching{Page("../x")}.isFailure)
        val shape=transcriptionShape(2)
        val body=geminiBody(transcriptionPrompt(true,2),shape,listOf(byteArrayOf(1),byteArrayOf(2)))
        val parts=body.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        check(parts.length()==3 && parts.getJSONObject(2).getString("text").contains("원고지"))
        check(parts.getJSONObject(0).getJSONObject("inlineData").getString("data")=="AQ==")
        check(parts.getJSONObject(1).getJSONObject("inlineData").getString("mimeType")=="image/jpeg")
        check(!geminiBody("review",responseShape(Work("t",Mode.ESSAY))).toString().contains("inlineData"))
        check(runCatching{transcriptionShape(4)}.isFailure)
    }
    @Test fun privateImages(){
        val images=PaperImages(ui.activity.application)
        val page=exampleSheet(images)
        check(images.file(page).length() in 1L..950000L)
        val b=images.preview(page,720)
        check(b.width<=720 && b.width>b.height);b.recycle()
        val data=images.upload(page.copy(turns=1))
        val rotated=android.graphics.BitmapFactory.decodeByteArray(data,0,data.size)
        check(rotated.height>rotated.width && rotated.height<=2048)
        rotated.recycle()
        val (id,uri)=images.camera()
        check(uri.scheme=="content" && uri.authority!!.endsWith(".capture"))
        images.file(page).copyTo(images.cameraFile(id))
        val copy=images.ingest(uri)
        check(images.file(copy).isFile)
        images.file(copy).delete();images.cameraFile(id).delete();images.file(page).delete()
        val invalid=images.camera().first
        images.cameraFile(invalid).writeText("empty")
        check(runCatching{images.ingest(null,invalid)}.isFailure && !images.cameraFile(invalid).exists())
    }
    @Test fun customPaperAndLateAnswer(){
        ui.runOnIdle{
            val vm=studio()
            vm.newPaper()
            val custom=Topic("Своё задание","문화 교류",listOf("왜 필요한가?","어떤 문제가 있는가?","누가 지원해야 하는가?"))
            val m=Manuscript(step=1,custom=custom,grid=false,pages=listOf(Page("a".repeat(32)),Page("b".repeat(32),2)))
            check(!m.copy(custom=custom.copy(tasks=List(3){"왜?"})).validTask)
            vm.updatePaper(vm.current!!,m)
            val old=vm.current!!
            check(old.taskText().contains("문화 교류") && old.taskText().contains("누가 지원해야 하는가?"))
            val saved=Studio(ui.activity.application).progress.draft!!
            check(saved.paper==m && saved.essayTopic==custom)
            vm.updatePaper(old,m.copy(pages=m.pages.reversed()))
            vm.acceptPages(old,scanRaw())
            check(vm.current!!.text.isEmpty())
            val j=org.json.JSONObject(scanRaw("문화","ok"))
            j.getJSONArray("pages").put(org.json.JSONObject().put("page",2).put("state","ok").put("text","는 중요하다."))
            vm.acceptPages(vm.current!!,j.toString())
            check(vm.current!!.text=="문화는 중요하다.")
            vm.discard(vm.current!!)
            vm.acceptPages(old,scanRaw())
            check(vm.progress.all.none{it.id==old.id})
        }
    }
    @Test @Config(qualifiers="ru-rRU-w320dp-h640dp-xhdpi") fun manualPaperOffline(){
        ui.runOnIdle{studio().newPaper()}
        click("Своё")
        ui.onNodeWithText("К снимкам").assertIsNotEnabled()
        click("Из курса")
        ui.onNodeWithText("К снимкам").performClick()
        ui.runOnIdle{
            val vm=studio()
            val w=vm.current!!
            vm.updatePaper(w,w.paper!!.copy(pages=listOf(Page("1".repeat(32)))))
        }
        click("Ввести текст вручную")
        ui.onNodeWithContentDescription("Текст рукописи").performTextInput("독서는 중요하다.")
        ui.onNodeWithText("Текст сверил · к разбору").performClick()
        ui.onNodeWithText("Сохранить работу").performClick()
        ui.runOnIdle{check(studio().current!!.submitted && studio().coach.reviews==0)}
    }
    @Test fun recheckRemovesOldAssessment(){
        ui.runOnIdle{
            val vm=studio()
            vm.newPaper()
            val id=vm.current!!.id
            vm.back()
            check(vm.progress.all.none{it.id==id})
            vm.newPaper()
            val m=Manuscript(step=1,pages=listOf(Page("a".repeat(32))))
            vm.updatePaper(vm.current!!,m)
            vm.acceptPages(vm.current!!,scanRaw("공부를 한다.","ok"))
            vm.confirmPaper()
            val w=vm.current!!
            vm.save(w.copy(aiFirst=validatedReview(essayJson().toString(),w,w.text,null)))
            check(vm.coach.reviews==1)
            vm.edit("매일 공부를 한다.")
            vm.recheckPaper()
            check(vm.coach.reviews==0 && vm.current!!.first==null && vm.current!!.text==w.text)
            check(vm.current!!.paper!!.original==listOf("공부를 한다."))
            vm.edit("운동을 한다.")
            vm.confirmPaper();vm.finish();vm.recheckPaper()
            check(vm.current!!.first=="운동을 한다." && vm.current!!.submitted)
        }
    }
}
