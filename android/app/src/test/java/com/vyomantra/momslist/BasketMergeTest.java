package com.vyomantra.momslist;
import static org.junit.Assert.*;
import org.junit.Test;
public class BasketMergeTest {
    String milk="[\"பால்\",\"1\",\"L\",false,\"\",\"\",\"\",0,\"a\",\"\"]";
    String rice=milk.replace("பால்","Rice").replace("\"a\"","\"b\"");
    String both="["+milk+","+rice+"]";
    @Test public void editWhileAdding(){
        String picked=milk.replace("false","true");
        assertEquals("["+picked+","+rice+"]",BasketMerge.merge("["+milk+"]","["+picked+"]",both));
    }
    @Test public void conflictingQuantityGoesToHistory(){
        assertNull(BasketMerge.merge(both,both.replace("1","2"),both.replace("1","3")));
    }
    @Test public void deleteWhileOtherPicks(){
        assertNull(BasketMerge.merge(both,"["+rice+"]",both.replace("false","true")));
    }
    @Test public void voiceAndTickSurvive(){
        String note=both.replace(",\"\"]",",\"audio\"]");
        assertEquals(note.replace("false","true"),BasketMerge.merge(both,note,both.replace("false","true")));
    }
}
