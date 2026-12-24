;; ask/15073, second try: if one bad JIT compilation is the cause, many compilations are needed, not many calls.  Makes new functions with keyword call sites all the time, runs each until C2 has compiled it, and checks every answer.  kw_churn.clj SECONDS SEED
(println (clojure-version) (System/getProperty "java.version") (mapv #(.getName ^java.lang.management.GarbageCollectorMXBean %) (java.lang.management.ManagementFactory/getGarbageCollectorMXBeans)))
(def secs (parse-long (or (first *command-line-args*) "20"))) (def seed (parse-long (or (second *command-line-args*) "1")))
(defrecord Rec [payload other])
(def wrong (atom 0)) (def fns (atom 0)) 
(defn tell [where m form] (when (< (swap! wrong inc) 5) (println "WRONG" where (class m) (keys m) "get:" (some? (get m :payload)) "again:" (some? (:payload m)) (pr-str form))))
(defn piece [^java.util.Random r m] ; statements around the call sites, so that every function is compiled differently
  (case (.nextInt r 8) 0 `(when (nil? (:payload ~m)) (tell :when ~m nil)) 1 `(let [p# (:payload ~m)] (when-not (identical? p# (get ~m :payload)) (tell :let ~m nil))) 2 `(when-let [o# (:other ~m)] (when (= o# :never) (println o#))) 3 `(when-not (identical? (:payload ~m) (:payload ~m :none)) (tell :two ~m nil))
    4 `(dotimes [i# 3] (when (nil? (:payload ~m)) (tell :loop ~m nil))) 5 `(when (and (map? ~m) (nil? (:payload ~m))) (tell :guard ~m nil)) 6 `(try (when (nil? (:payload ~m)) (tell :try ~m nil)) (catch RuntimeException e# (tell :catch ~m nil))) 7 `(let [f# (fn [] (:payload ~m))] (when (nil? (f#)) (tell :closure ~m nil)))))
(defn work [s end] (let [r (java.util.Random. s) m (gensym "m")]
  (while (< (System/nanoTime) (long end))
    (let [form `(fn [~m] ~@(repeatedly (inc (.nextInt r 5)) #(piece r m)) nil) f (eval form) mono (.nextInt r 3) k (keyword (str "pay" "load")) o (keyword (str "oth" "er"))]
      (dotimes [i 12000] (let [v (Object.)] (f (case (if (zero? mono) (rem i 3) (if (and (= mono 1) (> i 9000)) (rem i 3) 0)) 0 (array-map k v o i) 1 (assoc (zipmap (range 9) (range 9)) k v) 2 (->Rec v i)))) (when (zero? (rem i 8)) (byte-array 1500)))
      (swap! fns inc)))))
(let [end (+ (System/nanoTime) (* secs 1000000000))] (run! #(.join ^Thread %) (mapv #(doto (Thread. (fn [] (binding [*ns* (the-ns 'user)] (work (+ (* seed 1000) %) end)))) .start) (range 3))))
(println @fns "functions compiled and used, collections" (reduce + (map #(.getCollectionCount ^java.lang.management.GarbageCollectorMXBean %) (java.lang.management.ManagementFactory/getGarbageCollectorMXBeans))) "wrong" @wrong)
