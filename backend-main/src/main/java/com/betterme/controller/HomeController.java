package com.betterme.controller;

import com.betterme.home.HomeService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class HomeController {
    private final HomeService home;
    public HomeController(HomeService home) { this.home = home; }
    @GetMapping("/home")
    public String page(Authentication auth, Model model) {
        model.addAttribute("dashboard", home.dashboard(auth.getName()));
        return "home";
    }
    @GetMapping("/home/api")
    @ResponseBody
    public HomeService.Dashboard dashboard(Authentication auth) { return home.dashboard(auth.getName()); }
}
