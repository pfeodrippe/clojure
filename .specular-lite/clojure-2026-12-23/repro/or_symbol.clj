;; 25. A symbol in :or is now also compared with the key expressions of the pattern, so a key held in a local
;;     that has the name of a binding picks up the wrong default, or does not compile (core.clj, destmap* push1)
(println (clojure-version))
(defmacro t [form] `(println (pr-str '~form) "\n   =>" (try (pr-str (eval '~form)) (catch Throwable e# (str "does not compile: " (ex-message (or (ex-cause e#) e#)))))))
(t (let [id :user/id, {id id :or {id 0}} {:user/id 7}] id))
(t (let [k :name, {v k, k :k, :or {k :none}} {}] [v k]))
(t (let [other :name, {v other, k :k, :or {k :none}} {}] [v k]))
