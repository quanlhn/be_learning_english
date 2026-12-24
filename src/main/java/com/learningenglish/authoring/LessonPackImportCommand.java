package com.learningenglish.authoring;

import java.nio.file.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.LearningEnglishApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** Operator command: lesson-pack directory [--hide-previous] [--hide-missing]. Validates, approves and publishes every lesson. */
public final class LessonPackImportCommand {
    private LessonPackImportCommand() { }
    public static void main(String[] args) {
        if(args.length<1 || !Set.of("--hide-previous","--hide-missing").containsAll(options(args))) {
            System.err.println("Usage: LessonPackImportCommand <lesson-pack directory> [--hide-previous] [--hide-missing]");System.exit(2);
        }
        int failed=0;
        // Background workers stay off and the web port is random, so a running server is not disturbed.
        try(var context=new SpringApplicationBuilder(LearningEnglishApplication.class).run("--server.port=0","--server.address=127.0.0.1",
                "--app.telegram.enabled=false","--app.telegram.worker-enabled=false","--app.shadowing.worker-enabled=false","--app.matches.scheduling-enabled=false")) {
            var service=context.getBean(LessonPackImportService.class);var mapper=context.getBean(ObjectMapper.class);
            Path directory=Path.of(args[0]);UUID actor=service.importer();
            var counts=new EnumMap<LessonPackImportService.Outcome,Integer>(LessonPackImportService.Outcome.class);var areas=new TreeSet<String>();var keys=new HashSet<String>();
            List<Path> files;try(var list=Files.list(directory.resolve("lessons"))) { files=list.filter(file->file.toString().endsWith(".json")).sorted().toList(); }
            for(Path file:files) {
                for(var lesson:mapper.readValue(Files.readAllBytes(file),LessonPack.class).lessons()) {
                    keys.add(lesson.key());
                    try { counts.merge(service.importLesson(actor,lesson,directory.resolve("audio")),1,Integer::sum);areas.add(lesson.area().name()); }
                    catch(Exception failure) { failed++;System.err.println("FAILED "+lesson.key()+": "+failure.getMessage()); }
                }
            }
            System.out.println("Lessons: "+counts+", failed: "+failed);
            if(options(args).contains("--hide-previous") && failed==0) { System.out.println("Previous lessons hidden: "+service.hidePreviousLessons(areas)); }
            if(options(args).contains("--hide-missing") && failed==0) { System.out.println("Lessons no longer in this pack hidden: "+service.hideMissingLessons(keys)); }
        } catch(Exception failure) {
            // Connection details may be inside the message; print only the type.
            System.err.println("Lesson import failed ("+failure.getClass().getSimpleName()+").");System.exit(1);
        }
        System.exit(failed==0?0:1);
    }
    private static List<String> options(String[] args) { return List.of(args).subList(1,args.length); }
}
