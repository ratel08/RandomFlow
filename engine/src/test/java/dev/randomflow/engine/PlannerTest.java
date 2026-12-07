package dev.randomflow.engine;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class PlannerTest {
 @Test public void reproducible(){Planner a=new Planner(42),b=new Planner(42);for(int i=0;i<100;i++){assertEquals(a.action(15),b.action(15));assertEquals(a.waitMillis(2,15),b.waitMillis(2,15));}}
 @Test public void bounded(){Planner p=new Planner(7);for(int i=0;i<1000;i++){int w=p.waitMillis(2,15);assertTrue(w>=2000&&w<=15000);assertTrue((p.action(5)&5)!=0);}}
 @Test public void exclusions(){assertEquals(Arrays.asList("a","c"),Planner.eligible(Arrays.asList("a","b","c"),Collections.singleton("b")));}
 @Test(expected=IllegalArgumentException.class) public void rejectsEmptyMask(){new Planner(0).action(16);}
 @Test(expected=IllegalArgumentException.class) public void rejectsInvalidRange(){new Planner(0).waitMillis(9,2);}
}
