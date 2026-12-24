(ns names.wrap)
(def handler (fn handler [x] [:inner x]))
(def handler (let [h handler] (fn handler [x] [:outer (h x)])))
(defn run [] (handler 1))
