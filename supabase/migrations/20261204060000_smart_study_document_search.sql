-- Smart study-material search: full-text ranking, spelling tolerance and academic aliases.
create schema if not exists extensions;
create extension if not exists pg_trgm with schema extensions;

create or replace function public.search_study_documents(
  search_text text,
  result_limit integer default 40
)
returns table (
  document_id uuid,
  document_title text,
  document_description text,
  document_category text,
  academic_year integer,
  semester text,
  module_id uuid,
  module_title text,
  module_code text,
  qualification_title text,
  relevance real
)
language sql
stable
security invoker
set search_path = public, extensions
as $function$
  with input as (
    select
      lower(regexp_replace(trim(coalesce(search_text, '')), '[^a-zA-Z0-9]+', ' ', 'g')) as clean_query,
      lower(trim(coalesce(search_text, ''))) as raw_query
  ),
  expanded as (
    select clean_query,
      trim(
        replace(replace(replace(replace(replace(replace(replace(
          clean_query,
          'exam', 'examination exam question paper past paper'),
          'examination', 'examination exam question paper past paper'),
          'past paper', 'past paper previous examination exam question paper'),
          'memo', 'memo memorandum marking guideline answers solutions'),
          'assignment', 'assignment task assessment question'),
          'study guide', 'study guide learning guide tutorial letter'),
          'tutorial letter', 'tutorial letter study guide learning guide')
      ) as expanded_query
    from input
    where length(clean_query) >= 2
  ),
  candidates as (
    select
      d.id as document_id,
      d.title as document_title,
      coalesce(d.description, '') as document_description,
      coalesce(d.category, 'Other Study Materials') as document_category,
      d.academic_year,
      coalesce(d.semester, '') as semester,
      m.id as module_id,
      m.title as module_title,
      coalesce(m.code, '') as module_code,
      coalesce(q.title, '') as qualification_title,
      lower(regexp_replace(concat_ws(' ',
        d.title, d.description, d.category, d.academic_year::text, d.semester,
        m.title, m.code, q.title
      ), '[^a-zA-Z0-9]+', ' ', 'g')) as searchable_text,
      e.clean_query,
      e.expanded_query
    from public.documents d
    join public.modules m on m.id = d.module_id
    left join public.qualifications q on q.id::text = m.qualification_id::text
    cross join expanded e
    where d.published = true
  ),
  scored as (
    select c.*,
      case
        when c.searchable_text = c.clean_query then 120
        when lower(c.document_title) = c.clean_query or lower(c.module_code) = replace(c.clean_query, ' ', '') then 110
        when c.searchable_text like c.clean_query || '%' then 95
        when lower(c.document_title) like '%' || c.clean_query || '%' then 90
        when lower(c.module_title) like '%' || c.clean_query || '%' then 85
        when to_tsvector('simple', c.searchable_text) @@ websearch_to_tsquery('simple', c.expanded_query) then 70
        else 0
      end::real
      + greatest(
          extensions.similarity(lower(c.document_title), c.clean_query),
          extensions.similarity(lower(c.module_title), c.clean_query),
          extensions.similarity(lower(c.module_code), replace(c.clean_query, ' ', ''))
        ) * 25
      + (
          select count(*)::real * 2
          from unnest(string_to_array(c.expanded_query, ' ')) token
          where length(token) >= 3 and c.searchable_text like '%' || token || '%'
        ) as relevance_score,
      (
        to_tsvector('simple', c.searchable_text)
          @@ websearch_to_tsquery('simple', c.expanded_query)
        or c.searchable_text like '%' || c.clean_query || '%'
        or extensions.similarity(lower(c.document_title), c.clean_query) >= 0.12
        or extensions.similarity(lower(c.module_title), c.clean_query) >= 0.16
        or extensions.similarity(lower(c.module_code), replace(c.clean_query, ' ', '')) >= 0.20
        or exists (
          select 1
          from unnest(string_to_array(c.expanded_query, ' ')) token
          where length(token) >= 3 and c.searchable_text like '%' || token || '%'
        )
      ) as is_match
    from candidates c
  )
  select
    s.document_id, s.document_title, s.document_description,
    s.document_category, s.academic_year, s.semester,
    s.module_id, s.module_title, s.module_code, s.qualification_title,
    s.relevance_score
  from scored s
  where s.is_match
  order by s.relevance_score desc, s.document_title asc
  limit greatest(1, least(coalesce(result_limit, 40), 100));
$function$;

revoke all on function public.search_study_documents(text, integer) from public;
revoke all on function public.search_study_documents(text, integer) from anon;
grant execute on function public.search_study_documents(text, integer) to authenticated;
