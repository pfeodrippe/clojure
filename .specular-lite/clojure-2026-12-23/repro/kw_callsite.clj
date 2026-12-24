;; ask/15073: `(:payload m)` starts to return nil for a map that has the key, and stays so until the code is compiled again.  Hammers keyword call sites while the collector runs without a pause.  kw_callsite.clj SECONDS [virtual]
(println (clojure-version) (System/getProperty "java.vendor.version") (System/getProperty "java.version") (mapv #(.getName ^java.lang.management.GarbageCollectorMXBean %) (java.lang.management.ManagementFactory/getGarbageCollectorMXBeans)))
(def secs (parse-long (or (first *command-line-args*) "20"))) (def virtual? (= "virtual" (second *command-line-args*)))
(defrecord Rec [payload other]) (defrecord Other [other payload])
(def wrong (atom 0)) (def calls (java.util.concurrent.atomic.LongAdder.))
(defn tell [site m] (when (< (swap! wrong inc) 6) (println "WRONG at site" site (class m) "keys" (keys m) "get" (some? (get m :payload)) "identical key" (some #(identical? % :payload) (keys m)))))
;; 40 functions with one call site each, made by eval like code loaded from source; each is used with its own mix of map types
(def sites (vec (for [i (range 40)] (eval `(fn [m#] (when (and (map? m#) (nil? (:payload m#))) (tell ~i m#) :wrong))))))
(def k1 (str "pay" "load"))
(defn make [^long mix ^long n] ; keywords made from text each time, like a decoder does
  (let [k (keyword k1) v (Object.)]
    (case (int (if (zero? (rem n 1000)) (rem (quot n 1000) 6) (rem mix 6))) 0 (array-map k v (keyword "aws-xray") n) 1 (assoc {(keyword "aws-xray") n} k v) 2 (into (hash-map) (cons [k v] (map #(vector % %) (range 12)))) 3 (->Rec v n) 4 (->Other n v) 5 (sorted-map k v (keyword "zz") 1))))
(defn work [seed end] (loop [n (long seed) junk nil] (when (< (System/nanoTime) (long end))
  (dotimes [j 200] (let [i (rem (+ n j) 40) m (make i (+ n j))] ((nth sites i) m))) (.add ^java.util.concurrent.atomic.LongAdder calls 200) (when virtual? (Thread/yield)) (recur (+ n 200) (byte-array 2000)))))
(let [end (+ (System/nanoTime) (* secs 1000000000)) ths (mapv (fn [s] (let [f #(work (* s 7919) end)] (if virtual? (.start (Thread/ofVirtual) ^Runnable f) (doto (Thread. ^Runnable f) .start)))) (range (if virtual? 64 4)))] (run! #(.join ^Thread %) ths))
(println (.sum ^java.util.concurrent.atomic.LongAdder calls) "calls, collections" (reduce + (map #(.getCollectionCount ^java.lang.management.GarbageCollectorMXBean %) (java.lang.management.ManagementFactory/getGarbageCollectorMXBeans))) "wrong" @wrong)
