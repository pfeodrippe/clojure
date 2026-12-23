;; Deterministic variants (one thread drives; a second thread forces exactly one conflict).
(println "clojure" (clojure-version))
(defn settle [ag] (await ag) @ag)
;; A. the watch's transaction retries once
(let [a (ref 0) b (ref 0) ag (agent 0) tries (atom 0)]
  (add-watch a :w (fn [& _] (dosync
                              (when (= 1 (swap! tries inc)) @b @(future (dosync (alter b inc))))
                              (alter b inc))))
  (dosync (alter a inc) (send ag inc))
  (println "A. watch transaction retried" (dec @tries) "time(s): ref" @a "agent actions run" (settle ag) "(expected 1)"))
;; B. the watch's transaction throws and the watch handles it
(let [a (ref 0) b (ref 0) ag (agent 0)]
  (add-watch a :w (fn [& _] (try (dosync (alter b inc) (throw (Exception. "handled in the watch"))) (catch Exception _ nil))))
  (dosync (alter a inc) (send ag inc))
  (println "B. watch transaction aborted, exception handled in the watch: ref" @a "agent actions run" (settle ag) "(expected 1)"))
;; C. the watch throws
(let [a (ref 0) ag (agent 0)]
  (add-watch a :w (fn [& _] (throw (Exception. "watch"))))
  (println "C. watch throws:" (try (dosync (alter a inc) (send ag inc)) :no-exception (catch Exception e (str "dosync threw " (ex-message e))))
           "| ref" @a "agent actions run" (settle ag) "(expected 1)"))
;; D. control: watch transaction with no conflict
(let [a (ref 0) b (ref 0) ag (agent 0)]
  (add-watch a :w (fn [& _] (dosync (alter b inc))))
  (dosync (alter a inc) (send ag inc))
  (println "D. control, watch transaction commits first time: ref" @a "agent actions run" (settle ag) "(expected 1)"))
;; E. an executor that runs in the calling thread, action uses a transaction
(let [direct (reify java.util.concurrent.Executor (execute [_ r] (.run r)))
      a (ref 0) runs (atom []) ag1 (agent 0) ag2 (agent 0)]
  (println "E. send-via a calling-thread executor:"
    (try (dosync (alter a inc)
                 (send-via direct ag1 (fn [x] (swap! runs conj :ag1) (dosync (alter a inc)) (inc x)))
                 (send-via direct ag2 (fn [x] (swap! runs conj :ag2) (inc x)))) :no-exception
         (catch Throwable e (str "dosync threw " (class e))))
    "| runs" @runs "(expected [:ag1 :ag2])"))
(shutdown-agents)
