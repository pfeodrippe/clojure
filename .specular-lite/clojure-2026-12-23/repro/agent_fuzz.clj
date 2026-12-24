;; no bug expected: random sends (send, send-off, send-via, nested, held in transactions) to agents that fail and are restarted while others send.
;; Checked: every accepted action runs exactly once, one at a time per agent, in the order of its sender; await waits for the sender's earlier actions
(println (clojure-version))
(let [[seed secs] (map parse-long *command-line-args*) seed (or seed 1) secs (or secs 20) end (+ (System/nanoTime) (* secs 1000000000)) rounds (atom 0) bad (atom {}) total (atom 0)
      ex (java.util.concurrent.Executors/newFixedThreadPool 2 (reify java.util.concurrent.ThreadFactory (newThread [_ r] (doto (Thread. ^Runnable r) (.setDaemon true)))))
      chk (fn [k ok & info] (when-not ok (swap! bad update k (fnil conj []) info)))]
  (while (< (System/nanoTime) end)
    (let [rs (java.util.Random. (+ (* seed 100003) (swap! rounds inc))) na (inc (.nextInt rs 3)) mode (fn [] (if (.nextBoolean rs) :continue :fail))
          runs (vec (repeatedly na #(java.util.concurrent.ConcurrentLinkedQueue.))) busy (vec (repeatedly na #(java.util.concurrent.atomic.AtomicInteger.))) modes (vec (repeatedly na mode)) handled (vec (repeatedly na #(java.util.concurrent.atomic.AtomicInteger.)))
          agents (mapv (fn [i] (agent 0 :error-mode (modes i) :error-handler (fn [a e] (.incrementAndGet ^java.util.concurrent.atomic.AtomicInteger (handled i))))) (range na))
          accepted (vec (repeatedly na #(java.util.concurrent.ConcurrentLinkedQueue.))) thrown (vec (repeatedly na #(java.util.concurrent.atomic.AtomicInteger.))) stop (atom false)
          act (fn act [i id nest] (fn [st] (let [^java.util.concurrent.atomic.AtomicInteger b (busy i)] (chk :overlap (= 1 (.incrementAndGet b)) i id)
                 (.add ^java.util.Collection (runs i) id) (when (zero? (.nextInt (java.util.concurrent.ThreadLocalRandom/current) 3)) (Thread/yield))
                 (when nest (let [j (first nest)] (when (try (send-off (agents j) (act j [:nested id] nil)) true (catch RuntimeException _ false)) (.add ^java.util.Collection (accepted j) [:nested id])))) ; held until this action ends
                 (.decrementAndGet b) (if (and (not nest) (zero? (mod (hash id) 7))) (do (.incrementAndGet ^java.util.concurrent.atomic.AtomicInteger (thrown i)) (throw (ex-info "action" {}))) (inc st)))))
          restarter (future (while (not @stop) (doseq [a agents] (when (agent-error a) (try (restart-agent a @a) (catch RuntimeException _)))) (Thread/yield)))
          senders (mapv (fn [s] (let [seed2 (.nextLong rs)] (future (let [r (java.util.Random. seed2)] (dotimes [k 60]
                   (let [i (.nextInt r na) id [s k] nest (when (zero? (.nextInt r 6)) [(.nextInt r na)]) f (act i id nest) a (agents i)]
                     (when (try (case (.nextInt r 5) 0 (send a f) 1 (send-off a f) 2 (send-via ex a f) 3 (dosync (send a f)) (send-off a f)) true
                                (catch RuntimeException _ false)) (.add ^java.util.Collection (accepted i) id))
                     (when (and (zero? (.nextInt r 25)) (= :continue (modes i))) (let [mine (filter #(= s (first %)) (vec (accepted i)))] (await a) (chk :await (every? (set (vec (runs i))) mine) i id))))))))) (range 3))]
      (run! deref senders)
      ;; drain
      (let [limit (+ (System/nanoTime) 5000000000)] (while (and (not-every? true? (map #(= (count %1) (count %2)) runs accepted)) (< (System/nanoTime) limit)) (Thread/sleep 1))) (Thread/sleep 1)
      (reset! stop true) @restarter
      (dotimes [i na] (let [r (vec (runs i)) a (vec (accepted i))] (swap! total + (count r))
        (chk :once (= (frequencies r) (frequencies a)) i (modes i) (count r) (count a) (agent-error (agents i)))
        (doseq [s (range 3)] (let [xs (filter #(= s (first %)) r)] (chk :order (= xs (sort-by second xs)) i s xs)))
        (when-not (agent-error (agents i)) (chk :value (= @(agents i) (- (count r) (.get ^java.util.concurrent.atomic.AtomicInteger (thrown i)))) i (modes i) @(agents i) (count r) (thrown i)))))))
  (println @rounds "rounds" @total "actions, wrong" (update-vals @bad count)) (doseq [[k v] @bad x (take 3 v)] (println k (let [s (pr-str x)] (subs s 0 (min 300 (count s)))))))
(shutdown-agents) (System/exit 0)
