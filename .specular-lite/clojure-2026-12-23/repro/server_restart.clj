;; No injected pauses. stop-server, then start-server again with the same name; is the new one still registered?
(require '[clojure.core.server :as s])
(println "clojure" (clojure-version))
(let [n 200 lost (atom 0) ghosts (atom 0)]
  (dotimes [i n]
    (let [a (s/start-server {:name "repl" :port 0 :accept 'clojure.core.server/io-prepl})
          _ (s/stop-server "repl")
          b (s/start-server {:name "repl" :port 0 :accept 'clojure.core.server/io-prepl})]
      (Thread/sleep 5)
      (when-not (s/stop-server "repl")
        (swap! lost inc)
        (when-not (.isClosed b) (swap! ghosts inc))
        (.close b))
      (Thread/sleep 2)))
  (println "restarts" n "| new server missing from the registry, stop-server returned nil:" @lost "| of those still listening:" @ghosts))
(shutdown-agents)
