package studio.hanjul.writing
import org.junit.Assert.*
import org.junit.Test

class ProgressTest {
    @Test fun activityWindows(){
        val a=Work("a",Mode.ESSAY,day=24,text="수정",first="원본")
        val p=Progress(listOf(a,a.copy(id="b",day=23),a.copy(id="c",day=null),
            a.copy(id="d",day=30,first=a.text,mode=Mode.FREE),a.copy(id="e",day=0)),30,1)
        assertEquals(ActivitySummary(2,2,1,1),p.activity(7))
        assertEquals(ActivitySummary(3,3,2,2),p.activity(30))
    }
    @Test fun offlineTransfer(){
        val first=reviewTarget(Skill.LOGIC,emptyList())!!
        val prev=Work("target",Mode.TARGET,targetQuestion=first.question)
        val second=reviewTarget(Skill.LOGIC,listOf(prev))!!
        assertNotEquals(first.question,second.question)
        assertEquals(Skill.LOGIC,second.skill)
    }
    @Test fun essayBoundaries(){
        assertEquals("Ещё 1 до 600",essayLengthHint(599))
        assertEquals("В пределах цели",essayLengthHint(600))
        assertEquals("В пределах цели",essayLengthHint(700))
        assertEquals("Сверх цели · 1",essayLengthHint(701))
    }
    @Test fun revisionHighlight(){
        assertNull(changedSpan("같다","같다"))
        assertNull(changedSpan("문장 하나","문장"))
        assertEquals(3..3,changedSpan("학교 좋다.","학교 크다."))
        assertEquals(0..1,changedSpan("😀가","😁가"))
    }
    @Test fun wholeCourse() {
        assertEquals(12,chapters.size)
        assertEquals(96,lessons.size)
        assertEquals(96,lessons.distinctBy{it.title}.size)
        assertEquals(12,oldPositions.distinct().size)
        lessons.forEachIndexed {i,l->
            assertTrue("Lesson $i",listOf(l.question,l.cue,l.theory,l.hint,l.start,l.words,l.example,l.check,l.transfer).all {it.isNotBlank()})
            assertTrue(hasKorean(l.example) && hasKorean(l.transfer))
            if(i>=80) assertTrue(l.min in 150..600 && l.max in (l.min+1)..700)
        }
        val all=lessons.indices.map{sample.copy(index=it,id=it.toString()).finish(7,1)}
        assertEquals(HomeState.GRADUATE,Progress(all,7,100).home)
    }
    private val sample = Work("a",Mode.COURSE,0,"한글")
    @Test fun count() {
        assertEquals(7,lengthOf("한국어 공부.\n"))
        assertEquals(1,lengthOf("가"))
        assertEquals(2,lengthOf("가📝"))
        assertFalse(hasKorean("hello."))
    }
    @Test fun order() {
        val done=sample.finish(5,1)
        val today=sample.copy(id="b",index=1).finish(6,2)
        val draft=sample.copy(id="c")
        assertEquals(HomeState.FIRST,Progress(emptyList(),6,1).home)
        assertEquals(HomeState.NEXT,Progress(listOf(today),6,2).home)
        assertEquals(HomeState.REPEAT,Progress(listOf(done,today),6,1).home)
        assertEquals(HomeState.DRAFT,Progress(listOf(done,today,draft),6,1).home)
        val repeat=sample.copy(id="d",mode=Mode.REPEAT,parent="a").finish(6,3)
        assertEquals(HomeState.DONE,Progress(listOf(done,today,repeat),6,1).home)
    }
    @Test fun calendar() {
        val works=listOf(1L,2L,3L,3L).map {sample.finish(it,1)}
        assertEquals(3,Progress(works,3,1).streak)
        assertEquals(3,Progress(works,4,1).streak)
        assertEquals(0,Progress(works,5,1).streak)
        assertEquals(2,Progress(works,3,1).days[3L])
        assertEquals(4L,monday(10L))
    }
    @Test fun clockAndVersions() {
        val w=sample.copy(deadline=100,timed=true)
        assertNull(w.expire(99).first)
        val expired=w.expire(100)
        assertTrue(expired.reviewing)
        val edited=expired.copy(text="조금 더").finish(2,111)
        assertEquals("한글",edited.first)
        assertEquals("조금 더",edited.text)
        assertEquals(edited,edited.finish(3,333))
        assertFalse(w.copy(text=" ").finish(2,22).submitted)
    }

    @Test fun coverage(){
        check(drills.size==77)
        check(drills.values.map{it.kind}.toSet().size==4)
        drills.forEach { (i,d)->
            check(i<88 && i%8!=7 && d.parts.distinct().size==3)
            check(d.layout(i).sorted()==listOf(0,1,2))
            check(d.why.isNotBlank() && d.answer().isNotBlank())
            check((d.kind==Kind.GAP)==("___" in d.task))
            check(!d.correct(emptyList()) && !d.correct(listOf(2)))
            check(d.correct(if(d.kind==Kind.ORDER) listOf(0,1,2) else listOf(0)))
        }
    }
    @Test fun bankCoverage(){
        check(bank.size==312 && bank.distinctBy{it.ko}.size==312)
        check(bank.groupBy{it.group}.values.all{it.size==26})
        check(bank.all{it.ko.endsWith("다") && it.written.endsWith("다") && it.example.endsWith(".") && it.occurs(it.example)})
        check(bank.all{it.questions.size==3 && it.ru.isNotEmpty()})
        check(bank.first().recall("  근거를  제시하다."))
        check(!bank.first().recall("근거를 제시한다"))
        check(bank.first{it.ko=="사례를 들다"}.written=="사례를 든다")
        check(bank.first().occurs("저자는 두 가지 근거를 제시했다."))
    }
    @Test fun intervalLogic(){
        val first=Recall().attempt(10,true)
        check(first.due==11L && first.stage==0)
        check(first.attempt(10,true)==first)
        val three=first.attempt(11,true)
        val seven=three.attempt(14,true)
        val fourteen=seven.attempt(21,true)
        check(fourteen.due==35L && fourteen.stage==3)
        check(fourteen.attempt(35,true).stage==4)
        check(fourteen.attempt(35,false).due==36L)
        check(Recall.load(fourteen.serialize())==fourteen)
        val items=bank.take(2)
        val due=dueList(items,items.associate{it.ko to first},11,setOf(items[1].ko))
        check(due.first()==items[1])
    }
    @Test fun variedQueue(){
        val seen=mutableSetOf<String>()
        val groups=mutableSetOf<String>()
        repeat(12){
            val v=newPhrase(bank,seen,emptySet(),emptySet())!!
            groups.add(v.group);seen.add(v.ko)
        }
        check(groups.size==12)
        check(newPhrase(bank,emptySet(),setOf(bank.last().ko),setOf(bank.first().ko))==bank.last())
    }
    @Test fun techniqueCoverage(){
        assertEquals(lessons.size,techniques.size)
        assertEquals(96,techniques.distinctBy{it.edit}.size)
        assertEquals(96,techniques.distinctBy{it.model}.size)
        for(t in techniques){
            assertTrue(t.challenge.isNotBlank() && hasKorean(t.model))
            assertTrue(t.why.length>20 && t.edit.length>20)
        }
    }
    @Test fun completeMonth(){
        assertEquals(30,month.distinctBy{it.key}.size)
        assertEquals(14,month.filter{it.essay}.distinctBy{it.title}.size)
        assertEquals(8,month.count{it.mode==Mode.TARGET})
        assertEquals(listOf(1,4,7),month.take(7).mapIndexedNotNull{i,t->if(t.essay)i+1 else null})
        val works=month.mapIndexed{i,t->Work("d"+i,t.mode,t.index,"한국어",day=400L+i,parent=t.key)}
        fun state(list:List<Work>)=MonthProgress(Progress(list,5000L,1))
        for(n in 0..30){
            val progress=state(works.take(n))
            assertEquals(month.indices.filter{it>n},month.indices.filter(progress::previewOnly))
        }
        assertFalse(state(listOf(works.last().copy(day=null))).previewOnly(29))
        assertNull(state(works).next)
        assertEquals(1,state(works-works[1]).next)
        assertEquals(0,state(works.drop(1)+works.first().copy(parent="")).next)
        assertEquals(0,state(listOf(works.first().copy(day=null))).next)
    }
}
