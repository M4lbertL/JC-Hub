package com.jc.hub.model;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
public class FoundationTest {
    @Test public void generatedTreesAreSolvableAndScrambled() {
        for(int size=2;size<=8;size++) for(long seed=0;seed<1000;seed++) {
            Pipes game=new Pipes(size,seed);
            for(boolean reachable:Pipes.connected(size,game.solution())) assertTrue(reachable);
            assertFalse(game.isSolved());
            assertArrayEquals(game.snapshot(),new Pipes(size,seed).snapshot());
            int[] solution=game.solution();
            for(int i=0;i<size*size;i++) {
                int turns=0;
                while(game.tile(i)!=solution[i]&&turns++<4) game.turn(i);
                assertEquals(solution[i],game.tile(i));
            }
            assertTrue(game.isSolved());
        }
    }
    @Test public void rotationAndCopiesAreSafe() {
        for(int m=1;m<16;m++) assertEquals(m,Pipes.rotate(Pipes.rotate(Pipes.rotate(Pipes.rotate(m)))));
        Pipes p=new Pipes(4,42); int[] a=p.snapshot();Arrays.fill(a,0);assertFalse(Arrays.equals(a,p.snapshot()));
        assertFalse(Pipes.connected(2,new int[]{8,2,4,1})[1]);
    }
    @Test public void moneyUsesExactMinorUnits() {
        assertEquals(12345,Money.parseMinor("123.45"));assertEquals("0.01",Money.format(1));
        for(String s:new String[]{"0","-2","1.999","NaN","1e2","","1,20"}) {
            try { Money.parseMinor(s);fail(s); } catch(IllegalArgumentException expected) {}
        }
    }
    @Test public void vaultStepUpPolicy() {
        for(VaultPolicy.Action a:VaultPolicy.Action.values()) assertEquals(VaultPolicy.Requirement.UNLOCK_VAULT,VaultPolicy.requirement(false,a));
        assertEquals(VaultPolicy.Requirement.ALLOW,VaultPolicy.requirement(true,VaultPolicy.Action.COPY));
        assertEquals(VaultPolicy.Requirement.MASTER_PASSWORD,VaultPolicy.requirement(true,VaultPolicy.Action.EDIT));
        assertEquals(VaultPolicy.Requirement.MASTER_PASSWORD,VaultPolicy.requirement(true,VaultPolicy.Action.REVEAL));
    }
}
