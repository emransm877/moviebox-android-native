package org.emransm.moviebox.phone;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class TitleLinkTest {
 @Test public void acceptsCustomAndWebRoundTrip(){TitleLink a=TitleLink.parse("moviebox://watch?subjectId=1234567890123456789&season=5&episode=1");assertNotNull(a);assertEquals(5,a.season);assertEquals(1,a.episode);assertEquals(a.subjectId,TitleLink.parse(TitleLink.url(a.subjectId,a.season,a.episode)).subjectId);}
 @Test public void rejectsUntrustedAndAmbiguousInputs(){String[] invalid={"https://evil.example/moviebox-projects/watch/?subjectId=1","http://emransm877.github.io/moviebox-projects/watch/?subjectId=1","moviebox://watch?subjectId=1&subjectId=2","moviebox://watch?subjectId=1&season=-5","moviebox://watch?subjectId=1&episode=1","moviebox://watch?subjectId=1&season=0","moviebox://watch?subjectId=1&source=https%3A%2F%2Fevil.example","moviebox://user@watch?subjectId=1","moviebox://watch:80?subjectId=1","moviebox://watch?subjectId=1#bad","moviebox://watch?subjectId=1&season=99999","moviebox://watch?subjectId=%FF","moviebox://watch?subjectId=","moviebox://watch?subjectId=1&&season=5"};for(String value:invalid)assertNull(value,TitleLink.parse(value));}
 @Test public void requestedSeasonUsesFirstAvailableEpisode(){Map<Integer,int[]> all=new TreeMap<>();all.put(1,new int[]{1,2});all.put(5,new int[]{2,4});assertArrayEquals(new int[]{5,2},TitleLink.parse("moviebox://watch?subjectId=1&season=5").selection(all,true));}
 @Test public void missingSelectionNeverFallsBackToAnotherSeason(){Map<Integer,int[]> all=new TreeMap<>();all.put(1,new int[]{1});assertNull(TitleLink.parse("moviebox://watch?subjectId=1&season=5&episode=1").selection(all,true));assertNull(TitleLink.parse("moviebox://watch?subjectId=1&season=1&episode=8").selection(all,true));}
 @Test public void movieDoesNotAcceptSeriesSelection(){assertArrayEquals(new int[]{0,0},TitleLink.parse("moviebox://watch?subjectId=1").selection(Collections.emptyMap(),false));assertNull(TitleLink.parse("moviebox://watch?subjectId=1&season=5").selection(Collections.emptyMap(),false));}
 @Test public void offlineSharingHasSafeHomepageFallback(){assertEquals("https://emransm877.github.io/moviebox-projects/",TitleLink.shareUrl("offline:file:///storage/movie.mp4",0,0));}
 @Test public void seasonlessSeriesStartsFirstSeason(){Map<Integer,int[]> all=new HashMap<>();all.put(3,new int[]{4});all.put(1,new int[]{2});assertArrayEquals(new int[]{1,2},TitleLink.parse("moviebox://watch?subjectId=1").selection(all,true));}
}
