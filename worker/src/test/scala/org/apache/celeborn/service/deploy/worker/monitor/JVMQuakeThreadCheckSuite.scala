/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.apache.celeborn.service.deploy.worker.monitor

import java.util.concurrent.{ScheduledExecutorService, ThreadPoolExecutor, TimeUnit}

import org.apache.celeborn.CelebornFunSuite
import org.apache.celeborn.common.CelebornConf
import org.apache.celeborn.common.CelebornConf._
import org.apache.celeborn.common.util.ThreadUtils

class JVMQuakeThreadCheckSuite extends CelebornFunSuite {

  test("Thread health check - normal operation") {
    val conf = new CelebornConf()
      .set(WORKER_JVM_QUAKE_ENABLED.key, "true")
      .set(WORKER_JVM_QUAKE_THREAD_CHECK_ENABLED.key, "true")
      .set(WORKER_JVM_QUAKE_CHECK_INTERVAL.key, "100ms")

    val quake = new JVMQuake(conf)
    val pool = ThreadUtils.newDaemonCachedThreadPool("test-pool", 2)
    val scheduler = ThreadUtils.newDaemonSingleThreadScheduledExecutor("test-scheduler")

    quake.registerThreadPool("testPool", pool)
    quake.registerScheduler("testScheduler", scheduler)
    quake.start()

    Thread.sleep(300)

    assert(!pool.isShutdown)
    assert(!scheduler.isShutdown)

    quake.stop()
    pool.shutdown()
    scheduler.shutdown()
  }

  test("Thread health check disabled") {
    val conf = new CelebornConf()
      .set(WORKER_JVM_QUAKE_ENABLED.key, "true")
      .set(WORKER_JVM_QUAKE_THREAD_CHECK_ENABLED.key, "false")

    val quake = new JVMQuake(conf)
    val pool = ThreadUtils.newDaemonCachedThreadPool("test-pool", 2)

    quake.registerThreadPool("testPool", pool)
    quake.start()

    // Shutdown pool - should not trigger exit since check is disabled
    pool.shutdown()
    Thread.sleep(200)

    quake.stop()
  }

  test("Graceful shutdown does not trigger false alarm") {
    val conf = new CelebornConf()
      .set(WORKER_JVM_QUAKE_ENABLED.key, "true")
      .set(WORKER_JVM_QUAKE_THREAD_CHECK_ENABLED.key, "true")
      .set(WORKER_JVM_QUAKE_CHECK_INTERVAL.key, "100ms")

    val quake = new JVMQuake(conf)
    val pool = ThreadUtils.newDaemonCachedThreadPool("test-pool", 2)

    quake.registerThreadPool("testPool", pool)
    quake.start()

    Thread.sleep(200)

    // Stop quake first (sets shuttingDown flag)
    quake.stop()

    // Then shutdown pool - should not trigger exit
    pool.shutdown()
    Thread.sleep(200)
  }
}
