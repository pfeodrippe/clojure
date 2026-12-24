;; bug 9 every time, in one thread: a watch on the protocol's var extends the protocol too, at the moment when the outer extend has
;; changed the var but not yet the methods (core_deftype.clj:847)
(println (clojure-version))
(defprotocol P (describe [x]))
(add-watch #'P :also-long (fn [k v _ _] (remove-watch v k) (extend Long P {:describe (fn [_] "long")})))
(extend String P {:describe (fn [_] "string")})
(println "(extends? P Long)" (extends? P Long) "  (describe 1):" (try (describe 1) (catch Throwable t (ex-message t))))
(shutdown-agents)
