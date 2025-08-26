import streamlit as st
from google import genai
from langchain_google_genai import ChatGoogleGenerativeAI, GoogleGenerativeAIEmbeddings
from langchain_community.tools import DuckDuckGoSearchResults
from langchain.agents import initialize_agent, AgentType
from langchain_community.callbacks.streamlit import StreamlitCallbackHandler
from typing import List
from langchain_core.documents import Document
from langchain_core.tools import Tool
import requests
import time
from xml.etree import ElementTree as ET
import os
from dotenv import load_dotenv
from langchain_chroma import Chroma
from collections import Counter

load_dotenv() 
google_api = os.getenv("GOOGLE_API_KEY") 
client = genai.Client(api_key=google_api)

# Initialize Gemini embeddings
embeddings = GoogleGenerativeAIEmbeddings(model="models/embedding-001")

# Initialize Chroma vector store via LangChain interface
vector_store = Chroma(
    collection_name="example_collection",
    embedding_function=embeddings,
    persist_directory="./chroma_langchain_db", 
)

# PubMed Search Wrapper
class AbstractOnlyPubMedAPIWrapper:
    def __init__(self, top_k_results=10, batch_size=20, max_iterations=10, delay_between_calls=0.4, chunk_size=500, chunk_overlap=50):
        self.top_k_results = top_k_results
        self.batch_size = batch_size
        self.max_iterations = max_iterations
        self.delay_between_calls = delay_between_calls
        self.chunk_size = chunk_size
        self.chunk_overlap = chunk_overlap

    def _is_experimental(self, abstract):
        experimental_keywords = [
            "we found", "we observed", "our results", "in vivo", "in vitro",
            "treatment led to", "statistically significant", "this study demonstrates",
            "our experiments", "results show", "animal", "we report", "data indicate",
            "data show", "clinical trial", "biological assay", "experimental group",
            "control group", "correlation", "dose-dependent", "observed effect",
            "statistical analysis", "we confirmed", "we demonstrate", "experimental result"
        ]
        lower_abstract = abstract.lower()
        return any(keyword in lower_abstract for keyword in experimental_keywords)

    def _fetch_pubmed_ids(self, query):
        try:
            esearch_url = "https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esearch.fcgi"
            # Exclude review articles
            filtered_query = f"{query} NOT review[pt]"
            esearch_params = {
                "db": "pubmed",
                "term": filtered_query,
                "retmax": 1000,
                "retmode": "json"
            }
            response = requests.get(esearch_url, params=esearch_params, timeout=10)
            response.raise_for_status()
            data = response.json()
            return data.get('esearchresult', {}).get('idlist', [])
        except Exception as e:
            print(f"Error during ESearch: {e}")
            return []

    def _fetch_pubmed_articles(self, id_batch):
        try:
            efetch_url = "https://eutils.ncbi.nlm.nih.gov/entrez/eutils/efetch.fcgi"
            efetch_params = {"db": "pubmed", "id": ",".join(id_batch), "retmode": "xml"}
            response = requests.get(efetch_url, params=efetch_params, timeout=15)
            response.raise_for_status()
            return ET.fromstring(response.content)
        except Exception as e:
            print(f"Error during EFetch: {e}")
            return None

    def _extract_pub_date(self, article):
        pub_date = article.find('.//PubDate')
        if pub_date is not None:
            year = pub_date.findtext('Year')
            month = pub_date.findtext('Month')
            day = pub_date.findtext('Day')
            date_parts = [year, month, day]
            date_str = "-".join([part for part in date_parts if part])
            return date_str
        return "Unknown"

    def _parse_articles(self, root):
        docs = []
        if root is None:
            return docs
        for article in root.findall('.//PubmedArticle'):
            try:
                title = article.findtext('.//ArticleTitle', default="")
                abstract_texts = [abst.text for abst in article.findall('.//AbstractText') if abst.text]
                abstract = " ".join(abstract_texts).strip()
                if not abstract:
                    continue
                if self._is_experimental(abstract):
                    pub_date = self._extract_pub_date(article)
                    content = f"Title: {title}\nDate: {pub_date}\nAbstract:\n{abstract}"
                    docs.append(Document(page_content=content))
            except Exception as e:
                print(f"Error parsing article: {e}")
        return docs

    def _chunk_text(self, text):
        chunks = []
        start = 0
        text_len = len(text)
        while start < text_len:
            end = min(start + self.chunk_size, text_len)
            chunk = text[start:end]
            chunks.append(chunk)
            start += self.chunk_size - self.chunk_overlap
        return chunks

    def search_and_chunk(self, query, protein, disease, start_index=0, iteration_num=0):
        # iteration_num used to set chunk weight, max weight=5 for first 10 abstracts
        weight = max(5 - iteration_num, 1)

        all_ids = self._fetch_pubmed_ids(query)
        if not all_ids:
            print("No PubMed IDs found.")
            return [], []

        collected_docs = []
        i = start_index
        iterations = 0

        while len(collected_docs) < self.top_k_results and i < len(all_ids) and iterations < self.max_iterations:
            batch_ids = all_ids[i:i+self.batch_size]
            i += self.batch_size
            iterations += 1
            root = self._fetch_pubmed_articles(batch_ids)
            batch_docs = self._parse_articles(root)
            collected_docs.extend(batch_docs)
            if self.delay_between_calls > 0:
                time.sleep(self.delay_between_calls)

        collected_docs = collected_docs[:self.top_k_results]

        chunked_docs = []
        for doc_index, doc in enumerate(collected_docs):
            chunks = self._chunk_text(doc.page_content)
            for idx, chunk in enumerate(chunks):
                metadata = {
                    "protein": protein,
                    "disease": disease,
                    "doc_index": doc_index,
                    "chunk_index": idx,
                    "weight": weight
                }
                chunked_docs.append((chunk, metadata))

        return chunked_docs, collected_docs


pub_med_wrapper = AbstractOnlyPubMedAPIWrapper(top_k_results=10)
search = DuckDuckGoSearchResults(num_results=15)

# Chroma Storage
def store_in_chroma(chunks_with_meta):
    docs_to_add = []
    ids_to_add = []
    for chunk, metadata in chunks_with_meta:
        docs_to_add.append(Document(page_content=chunk, metadata=metadata))
        chunk_id = f"{metadata['protein']}_{metadata['disease']}_{metadata['doc_index']}_{metadata['chunk_index']}"
        ids_to_add.append(chunk_id)
    vector_store.add_documents(docs_to_add, ids=ids_to_add)

# Chroma Retrieval Function for RAG prioritizing higher weight
def retrieve_from_chroma_weighted(query, top_k=40):
    # Retrieve more than needed, then sort by weight in Python
    retrieved_docs = vector_store.similarity_search(query, k=top_k)
    # Sort by weight descending, default weight=0 if missing
    retrieved_docs_sorted = sorted(retrieved_docs, key=lambda d: d.metadata.get("weight", 0), reverse=True)
    # Return combined text of top 20 highest weight docs
    top_docs = retrieved_docs_sorted[:20]
    combined_docs = "\n\n".join(doc.page_content for doc in top_docs)
    return combined_docs

# Protein Extraction with LLM
def extract_med_terms(response):
    medical_prompt = (
        f"Please extract the names of proteins "
        f"mentioned in the following text. Only return the list of proteins, separated by commas, "
        f"without any additional explanation:\n\n{response}"
    )
    medical_terms_response = client.models.generate_content(
        model="gemini-2.0-flash",
        contents=medical_prompt
    )
    terms_text = medical_terms_response.text.strip()
    medical_terms = [term.strip() for term in terms_text.split(",") if term.strip()]
    return medical_terms

# Generate Summarization Query
def generate_medical_query(keywords, original_prompt):
    medical_query = (
        f"Relate each of the following proteins to the user’s question: '{original_prompt}'.\n"
        f"For each protein, provide a succinct yet comprehensive explanation (2-3 sentences) of how it connects to the question.\n"
        f"Format the output as:\n\n"
        f"- **Term**: Explanation\n\n"
        f"Proteins: {', '.join(keywords)}"
    )
    return medical_query

# Reflector function to check info sufficiency
def reflector_agent(content, protein, disease):
    reflection_prompt = (
        f"Here is some information about the relationship between the protein '{protein}' and the disease '{disease}':\n\n"
        f"{content}\n\n"
        f"Based on this information, is the relationship between '{protein}' and '{disease}' well-supported by experimental evidence? "
        f"Respond with only 'Yes' or 'No'."
    )
    response = client.models.generate_content(
        model="gemini-2.0-flash",
        contents=reflection_prompt
    )
    verdict = response.text.strip()
    return verdict

# Start Streamlit App
st.title("🔎Target Protein Analyzer - Powered By Gemini")

if "messages" not in st.session_state:
    st.session_state["messages"] = [
        {"role": "assistant", "content": "Hi, I can search the web. How can I help you?"}
    ]

for msg in st.session_state.messages:
    st.chat_message(msg["role"]).write(msg['content'])

if prompt := st.chat_input(placeholder="Enter Your Question Here"):
    st.session_state.messages.append({"role": "user", "content": prompt})
    st.chat_message("user").write(prompt)

    llm = ChatGoogleGenerativeAI(model="gemini-2.0-flash", temperature=0, max_tokens=None, 
                                 timeout=None, max_retries=2)

    web_searches = search.invoke(prompt)
    with st.expander(f"🔎 DuckDuckGo Search Results"):
        st.write(web_searches)

    protein_list = extract_med_terms(web_searches)
    protein_list_text = "Proteins: " + ", ".join(protein_list)
    st.session_state.messages.append({'role': 'assistant', "content": protein_list_text})
    st.write(protein_list_text)

    # PubMed search + ChromaDB store
    for protein in protein_list:
        query = f"{protein} AND {prompt}"
        chunks_with_meta, full_docs = pub_med_wrapper.search_and_chunk(query, protein, prompt, iteration_num=0)
        if not chunks_with_meta:
            print(f"No abstracts found for query: {query}")
        else:
            store_in_chroma(chunks_with_meta)

        with st.expander(f"📄 PubMed Abstracts for {protein}"):
            for doc in full_docs:
                st.write(doc.page_content)

    retriever_tools = [
        Tool.from_function(
            name="Abstract Chunk Retriever",
            description="Retrieve relevant chunks of PubMed abstracts about proteins and diseases using semantic search " \
            "from vector DB, prioritizing chunks with higher weights.",
            func=lambda query: retrieve_from_chroma_weighted(query)
        )
    ]

    retriever_agent = initialize_agent(retriever_tools, llm, agent=AgentType.ZERO_SHOT_REACT_DESCRIPTION, handle_parsing_errors=True)

    st_cb = StreamlitCallbackHandler(st.container(), expand_new_thoughts=False)

    if protein_list:
        disease = prompt
        max_iterations = 5  # limit to avoid infinite loops

        proteins_with_sufficient_info = []
        proteins_with_insufficient_info = []

        for protein in protein_list:
            start_index = 0
            st.write(f"\n🔍 Starting evaluation for protein: {protein}")

            succeeded = False

            for iteration in range(max_iterations):
                st.write(f"🔄 RAG iteration {iteration+1} for {protein} and {disease}")

                retrieved_content = retriever_agent.run(
                    [{"role": "user", "content": f"Retrieve relevant abstracts about {protein} and {disease}"}],
                    callbacks=[st_cb]
                )

                verdict = reflector_agent(
                    content=retrieved_content,
                    protein=protein,
                    disease=disease
                )
                st.write(f"Information Enough for {protein}: {verdict.strip()}")

                if verdict.strip().lower() == "yes":
                    st.write(f"✅ Adding to sufficient: {protein}")
                    proteins_with_sufficient_info.append(protein)
                    succeeded = True
                    break
                else:
                    start_index += pub_med_wrapper.batch_size
                    new_chunks, full_docs = pub_med_wrapper.search_and_chunk(
                        f"{protein} AND {disease}", protein, disease, start_index=start_index, iteration_num=iteration+1
                    )
                    if new_chunks:
                        store_in_chroma(new_chunks)
                        st.write("Retrieved more abstracts and updated database. Continuing to next iteration...")
                    else:
                        st.write(f"No more abstracts found for {protein}. Stopping iterations.")
                        break
            
            if not succeeded:
                st.write(f"⚠️ Adding to insufficient: {protein}")
                proteins_with_insufficient_info.append(protein)

        # --- Summarize and display results in two sections ---

        if proteins_with_sufficient_info:
            st.markdown("### ✅ Proteins with Sufficient Evidence")
            sufficient_query = generate_medical_query(proteins_with_sufficient_info, prompt)
            sufficient_response = retriever_agent.run(
                [{"role": "user", "content": sufficient_query}],
                callbacks=[st_cb]
            )
            st.session_state.messages.append({'role': 'assistant', 'content': sufficient_response})
            st.write(sufficient_response)

        if proteins_with_insufficient_info:
            st.markdown("### ⚠️ Proteins That Might Have Insufficient Evidence")
            insufficient_query = generate_medical_query(proteins_with_insufficient_info, prompt)
            insufficient_response = retriever_agent.run(
                [{"role": "user", "content": insufficient_query}],
                callbacks=[st_cb]
            )
            st.session_state.messages.append({'role': 'assistant', 'content': insufficient_response})
            st.write(insufficient_response)
