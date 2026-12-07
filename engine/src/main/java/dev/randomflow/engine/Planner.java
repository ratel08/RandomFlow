package dev.randomflow.engine;
import java.util.*;
public final class Planner {
    public static final int TAP=1, SWIPE=2, SCROLL=4, BACK=8, SWITCH=16;
    public static final int LOCAL=TAP|SWIPE|SCROLL|BACK;
    private final Random random;
    public Planner(long seed){ random=new Random(seed); }
    public long nextSeed(){ return random.nextLong(); }
    public int waitMillis(int minSeconds,int maxSeconds){
        if(minSeconds<1 || maxSeconds<minSeconds || maxSeconds>120) throw new IllegalArgumentException("wait range");
        int low=minSeconds*1000, high=maxSeconds*1000;
        return low+random.nextInt(high-low+1);
    }
    public int action(int mask){
        int[] choices={TAP,SWIPE,SCROLL,BACK}; List<Integer> enabled=new ArrayList<>();
        for(int a:choices) if((a&mask)!=0) enabled.add(a);
        if(enabled.isEmpty()) throw new IllegalArgumentException("no action");
        return enabled.get(random.nextInt(enabled.size()));
    }
    public int index(int bound){return random.nextInt(bound);}
    public static String name(int a){switch(a){case TAP:return "tap";case SWIPE:return "swipe";case SCROLL:return "scroll";case BACK:return "back";default:return "unknown";}}
    public static <T> List<T> eligible(Collection<T> approved, Set<T> excluded){List<T> result=new ArrayList<>(); for(T item:approved) if(!excluded.contains(item)) result.add(item);return result;}
}
