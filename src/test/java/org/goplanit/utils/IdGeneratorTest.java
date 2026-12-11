package org.goplanit.utils;

import org.goplanit.utils.id.IdGenerator;
import org.goplanit.utils.id.IdGroupingToken;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link IdGenerator} taking ids from several threads at once
 * <p>
 * A race does not show on every run, so these tests may pass on code that is not thread safe; they fail when one does.
 * </p>
 */
public class IdGeneratorTest {

  /** the threads taking ids at once */
  private static final int NUMBER_OF_THREADS = 8;

  /**
   * Run the same task on every thread at once, each starting when all are ready, and collect their results
   *
   * @param task to run on each thread
   * @return the results, one per thread
   * @param <T> the type of a result
   * @throws Exception when a task fails
   */
  private static <T> List<T> runOnAllThreadsAtOnce(Callable<T> task) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(NUMBER_OF_THREADS);
    try {
      var ready = new CountDownLatch(NUMBER_OF_THREADS);
      var start = new CountDownLatch(1);
      var futures = new ArrayList<Future<T>>();
      for (int thread = 0; thread < NUMBER_OF_THREADS; ++thread) {
        futures.add(pool.submit(() -> {
          ready.countDown();
          start.await();
          return task.call();
        }));
      }
      ready.await();
      start.countDown();
      var results = new ArrayList<T>();
      for (var future : futures) {
        results.add(future.get());
      }
      return results;
    } finally {
      pool.shutdown();
    }
  }

  /**
   * Each thread makes new tokens and takes ids from each: every token's ids run from 0 without gaps or repeats, while
   * the tokens register in the generator's one map of tokens at the same time
   *
   * @throws Exception when a thread fails
   */
  @Test
  public void idsOfNewTokensOnSeveralThreads() throws Exception {
    final int tokensPerThread = 200;
    final int idsPerToken = 100;
    var allInOrder = runOnAllThreadsAtOnce(() -> {
      for (int tokenIndex = 0; tokenIndex < tokensPerThread; ++tokenIndex) {
        var token = IdGenerator.createIdGroupingToken("idGeneratorTest");
        for (long expected = 0; expected < idsPerToken; ++expected) {
          if (IdGenerator.generateId(token, IdGeneratorTest.class) != expected) {
            return false;
          }
        }
      }
      return true;
    });
    allInOrder.forEach(inOrder -> assertTrue(inOrder));
  }

  /**
   * Every thread takes ids from one token: together they are 0 up to the number taken, each once
   *
   * @throws Exception when a thread fails
   */
  @Test
  public void idsOfOneTokenOnSeveralThreads() throws Exception {
    final int idsPerThread = 10_000;
    IdGroupingToken token = IdGenerator.createIdGroupingToken("idGeneratorTest");
    var idsPerThreadTaken = runOnAllThreadsAtOnce(() -> {
      var ids = new ArrayList<Long>(idsPerThread);
      for (int index = 0; index < idsPerThread; ++index) {
        ids.add(IdGenerator.generateId(token, IdGeneratorTest.class));
      }
      return ids;
    });
    var taken = new BitSet();
    int count = 0;
    for (var ids : idsPerThreadTaken) {
      for (var id : ids) {
        assertTrue(id >= 0 && !taken.get(id.intValue()), "id taken twice or below 0: " + id);
        taken.set(id.intValue());
        ++count;
      }
    }
    assertEquals(NUMBER_OF_THREADS * idsPerThread, count);
    assertEquals(count, taken.cardinality());
    assertEquals(count, taken.nextClearBit(0));
  }
}
