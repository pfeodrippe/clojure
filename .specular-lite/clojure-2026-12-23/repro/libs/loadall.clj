(def lines (map #(clojure.string/split % #" ") (clojure.string/split-lines (slurp "lib.ns"))))
(set! *warn-on-reflection* true)
(defn root [e] (last (take-while some? (iterate ex-cause e))))
(doseq [[lib n] lines]
  (let [p (promise) w *err*
        t (Thread. nil (bound-fn [] (deliver p (try (binding [*out* w] (require (symbol n))) "ok"
                           (catch Throwable e (str (ex-message e) " | " (.getSimpleName (class (root e))) ": " (first (clojure.string/split-lines (or (ex-message (root e)) "")))))))) "load" 16000000)]
    (.setDaemon t true) (.start t)
    (println lib n "=>" (deref p 60000 "TIMEOUT") )))
(System/exit 0)
