package com.vyomantra.momslist;
import org.junit.Test;
import static org.junit.Assert.*;
public class ShoppingTextTest {
    @Test public void quantities(){
        assertArrayEquals(new String[]{"rice","2","kg"},ShoppingText.split(" 2 kg rice "));
        assertArrayEquals(new String[]{"பால்","1.5","L"},ShoppingText.split("1,5L பால்"));
        assertArrayEquals(new String[]{"7 Up","",""},ShoppingText.split("7 Up"));
        assertArrayEquals(new String[]{"eggs","1","dozen"},ShoppingText.split("1 dozen eggs"));
    }
}
