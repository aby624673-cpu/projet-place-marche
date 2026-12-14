package com.placemarche.util;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CacheTtlTest {

    @Test
    void la_deuxieme_lecture_vient_du_cache() {
        CacheTtl<String, Integer> cache = new CacheTtl<>(10_000, 100, true);
        AtomicInteger calculs = new AtomicInteger();
        assertEquals(1, cache.obtenir("a", calculs::incrementAndGet));
        assertEquals(1, cache.obtenir("a", calculs::incrementAndGet));
        assertEquals(1, calculs.get());
        assertEquals(1, cache.succes());
        assertEquals(1, cache.echecs());
    }

    @Test
    void une_entree_expire_apres_sa_duree_de_vie() throws InterruptedException {
        CacheTtl<String, Integer> cache = new CacheTtl<>(40, 100, true);
        AtomicInteger calculs = new AtomicInteger();
        cache.obtenir("a", calculs::incrementAndGet);
        Thread.sleep(80);
        assertEquals(2, cache.obtenir("a", calculs::incrementAndGet));
    }

    @Test
    void l_invalidation_force_le_recalcul() {
        CacheTtl<String, Integer> cache = new CacheTtl<>(10_000, 100, true);
        AtomicInteger calculs = new AtomicInteger();
        cache.obtenir("a", calculs::incrementAndGet);
        cache.obtenir("b", calculs::incrementAndGet);
        cache.invaliderSi(cle -> cle.equals("a"));
        assertEquals(3, cache.obtenir("a", calculs::incrementAndGet));
        assertEquals(2, cache.obtenir("b", calculs::incrementAndGet));
        cache.invaliderTout();
        assertEquals(0, cache.taille());
    }

    @Test
    void un_cache_desactive_calcule_toujours() {
        CacheTtl<String, Integer> cache = new CacheTtl<>(10_000, 100, false);
        AtomicInteger calculs = new AtomicInteger();
        cache.obtenir("a", calculs::incrementAndGet);
        cache.obtenir("a", calculs::incrementAndGet);
        assertEquals(2, calculs.get());
    }

    @Test
    void la_taille_est_bornee() {
        CacheTtl<Integer, Integer> cache = new CacheTtl<>(10_000, 10, true);
        for (int i = 0; i < 100; i++) {
            cache.obtenir(i, () -> 1);
        }
        assertTrue(cache.taille() <= 10);
    }
}
