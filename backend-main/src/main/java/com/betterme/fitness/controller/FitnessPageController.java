package com.betterme.fitness.controller;

import com.betterme.fitness.dto.FitnessViews.Defaults;
import com.betterme.fitness.service.WeatherService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class FitnessPageController {
    private final WeatherService weather;
    public FitnessPageController(WeatherService weather) { this.weather = weather; }

    @GetMapping("/fitness")
    public String page(Model model) {
        model.addAttribute("fitnessDefaults", new Defaults(weather.defaultCity()));
        return "fitness";
    }
}
